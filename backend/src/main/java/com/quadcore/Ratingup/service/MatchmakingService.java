package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.game.MatchmakingJoinRequestDTO;
import com.quadcore.Ratingup.dto.game.MatchmakingQueueResponseDTO;
import com.quadcore.Ratingup.dto.game.TimeControlDTO;
import com.quadcore.Ratingup.enums.MatchmakingStatus;
import com.quadcore.Ratingup.enums.TimeControlCategory;
import com.quadcore.Ratingup.event.MatchFoundEvent;
import com.quadcore.Ratingup.event.MatchmakingExpiredEvent;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.model.game.Game;
import com.quadcore.Ratingup.model.game.MatchmakingQueueEntry;
import com.quadcore.Ratingup.model.game.PlayerRating;
import com.quadcore.Ratingup.repository.MatchmakingQueueRepository;
import com.quadcore.Ratingup.repository.PlayerRatingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MatchmakingService {

    static final int INITIAL_RATING_RANGE = 150;
    static final int RATING_RANGE_STEP = 100;
    static final int RATING_EXPANSION_INTERVAL_SECONDS = 15;
    static final int OPEN_MATCH_AFTER_SECONDS = 60;
    static final int QUEUE_TIMEOUT_SECONDS = 180;

    private final MatchmakingQueueRepository queueRepository;
    private final PlayerRatingRepository playerRatingRepository;
    private final GameService gameService;
    private final ApplicationEventPublisher eventPublisher;

    public int allowedRatingDiff(LocalDateTime joinedAt, LocalDateTime now) {
        if (joinedAt == null) return INITIAL_RATING_RANGE;
        long waitSeconds = Math.max(0, Duration.between(joinedAt, now).getSeconds());
        if (waitSeconds >= OPEN_MATCH_AFTER_SECONDS) {
            return Integer.MAX_VALUE;
        }
        int expansions = (int) (waitSeconds / RATING_EXPANSION_INTERVAL_SECONDS);
        return INITIAL_RATING_RANGE + expansions * RATING_RANGE_STEP;
    }

    public boolean isExpired(MatchmakingQueueEntry entry, LocalDateTime now) {
        return entry.getJoinedAt() != null
                && Duration.between(entry.getJoinedAt(), now).getSeconds() >= QUEUE_TIMEOUT_SECONDS;
    }

    @Transactional
    public MatchmakingQueueResponseDTO joinQueue(Long userId, MatchmakingJoinRequestDTO request) {
        TimeControlDTO tc = request == null ? TimeControlDTO.DEFAULT : request.toTimeControl();
        LocalDateTime now = LocalDateTime.now();

        MatchmakingQueueEntry myEntry = resolveEntryForJoin(userId, tc, now);

        List<MatchmakingQueueEntry> candidates = queueRepository.findWaitingCandidatesForUpdate(
                MatchmakingStatus.WAITING, tc.initialSeconds(), tc.incrementSeconds(), userId);

        MatchmakingQueueEntry bestOpponent = selectBestOpponent(myEntry, candidates, now);
        if (bestOpponent != null) {
            MatchmakingQueueEntry matchedSelf = createMatch(myEntry, bestOpponent, tc);
            return toResponse(matchedSelf);
        }

        MatchmakingQueueEntry saved = queueRepository.save(myEntry);
        return toResponse(saved);
    }

    @Transactional
    public void leaveQueue(Long userId) {
        MatchmakingQueueEntry entry = queueRepository.findByUserIdAndStatus(userId, MatchmakingStatus.WAITING)
                .orElseThrow(() -> new ResourceNotFoundException("Você não está na fila de matchmaking"));

        entry.setStatus(MatchmakingStatus.CANCELLED);
        queueRepository.save(entry);
    }

    @Transactional
    public Optional<MatchmakingQueueResponseDTO> getQueueStatus(Long userId) {
        Optional<MatchmakingQueueEntry> waitingOpt =
                queueRepository.findByUserIdAndStatus(userId, MatchmakingStatus.WAITING);
        if (waitingOpt.isEmpty()) {
            return Optional.empty();
        }

        MatchmakingQueueEntry entry = waitingOpt.get();
        LocalDateTime now = LocalDateTime.now();
        if (isExpired(entry, now)) {
            expireEntry(entry, false);
        }
        return Optional.of(toResponse(entry));
    }

    @Scheduled(fixedDelayString = "${app.matchmaking.poll-ms:5000}")
    @Transactional
    public int processWaitingQueue() {
        List<MatchmakingQueueEntry> waitingEntries = queueRepository.findByStatusOrderByJoinedAtAsc(MatchmakingStatus.WAITING);
        if (waitingEntries.isEmpty()) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();
        List<MatchmakingQueueEntry> activeEntries = new ArrayList<>();
        for (MatchmakingQueueEntry entry : waitingEntries) {
            if (isExpired(entry, now)) {
                expireEntry(entry, false);
            } else {
                activeEntries.add(entry);
            }
        }

        Map<TimeControlDTO, List<MatchmakingQueueEntry>> byTimeControl = activeEntries.stream()
                .collect(Collectors.groupingBy(MatchmakingQueueEntry::timeControl, LinkedHashMap::new, Collectors.toList()));

        int matchesCreated = 0;
        Set<Long> pairedIds = new HashSet<>();

        for (Map.Entry<TimeControlDTO, List<MatchmakingQueueEntry>> group : byTimeControl.entrySet()) {
            List<MatchmakingQueueEntry> entries = group.getValue();
            for (int i = 0; i < entries.size(); i++) {
                MatchmakingQueueEntry first = entries.get(i);
                if (first.getId() != null && pairedIds.contains(first.getId())) {
                    continue;
                }

                MatchmakingQueueEntry opponent = findBestPair(first, entries, i + 1, pairedIds, now);
                if (opponent != null) {
                    createMatch(first, opponent, group.getKey());
                    if (first.getId() != null) pairedIds.add(first.getId());
                    if (opponent.getId() != null) pairedIds.add(opponent.getId());
                    matchesCreated++;
                }
            }
        }
        return matchesCreated;
    }

    private MatchmakingQueueEntry resolveEntryForJoin(Long userId, TimeControlDTO tc, LocalDateTime now) {
        Optional<MatchmakingQueueEntry> existingOpt =
                queueRepository.findByUserIdAndStatus(userId, MatchmakingStatus.WAITING);

        int rating = currentRating(userId, tc.category());
        if (existingOpt.isPresent()) {
            MatchmakingQueueEntry existing = existingOpt.get();
            if (isExpired(existing, now)) {
                expireEntry(existing, true);
            } else if (!existing.timeControl().equals(tc)) {
                existing.setStatus(MatchmakingStatus.CANCELLED);
                queueRepository.saveAndFlush(existing);
            } else {
                existing.setRating(rating);
                return existing;
            }
        }

        MatchmakingQueueEntry entry = new MatchmakingQueueEntry();
        entry.setUserId(userId);
        entry.applyTimeControl(tc);
        entry.setRating(rating);
        entry.setStatus(MatchmakingStatus.WAITING);
        entry.setJoinedAt(now);
        return entry;
    }

    private MatchmakingQueueEntry selectBestOpponent(
            MatchmakingQueueEntry myEntry,
            List<MatchmakingQueueEntry> candidates,
            LocalDateTime now) {
        MatchmakingQueueEntry best = null;
        int bestDiff = Integer.MAX_VALUE;

        for (MatchmakingQueueEntry candidate : candidates) {
            if (isExpired(candidate, now)) {
                expireEntry(candidate, false);
                continue;
            }
            if (!areCompatible(myEntry, candidate, now)) {
                continue;
            }
            int diff = Math.abs(myEntry.getRating() - candidate.getRating());
            if (diff < bestDiff) {
                bestDiff = diff;
                best = candidate;
            }
        }
        return best;
    }

    private MatchmakingQueueEntry findBestPair(
            MatchmakingQueueEntry first,
            List<MatchmakingQueueEntry> entries,
            int startIdx,
            Set<Long> pairedIds,
            LocalDateTime now) {
        MatchmakingQueueEntry best = null;
        int bestDiff = Integer.MAX_VALUE;

        for (int j = startIdx; j < entries.size(); j++) {
            MatchmakingQueueEntry candidate = entries.get(j);
            if (candidate.getId() != null && pairedIds.contains(candidate.getId())) {
                continue;
            }
            if (first.getUserId().equals(candidate.getUserId())) {
                continue;
            }
            if (!areCompatible(first, candidate, now)) {
                continue;
            }
            int diff = Math.abs(first.getRating() - candidate.getRating());
            if (diff < bestDiff) {
                bestDiff = diff;
                best = candidate;
            }
        }
        return best;
    }

    private boolean areCompatible(MatchmakingQueueEntry first, MatchmakingQueueEntry second, LocalDateTime now) {
        int maxAllowed = Math.max(
                allowedRatingDiff(first.getJoinedAt(), now),
                allowedRatingDiff(second.getJoinedAt(), now)
        );
        return Math.abs(first.getRating() - second.getRating()) <= maxAllowed;
    }

    private MatchmakingQueueEntry createMatch(
            MatchmakingQueueEntry first,
            MatchmakingQueueEntry second,
            TimeControlDTO tc) {
        Game game = gameService.createMatchedGame(first.getUserId(), second.getUserId(), tc);

        first.setStatus(MatchmakingStatus.MATCHED);
        first.setMatchedGameId(game.getId());
        second.setStatus(MatchmakingStatus.MATCHED);
        second.setMatchedGameId(game.getId());

        MatchmakingQueueEntry savedFirst = queueRepository.save(first);
        MatchmakingQueueEntry savedSecond = queueRepository.save(second);

        eventPublisher.publishEvent(new MatchFoundEvent(
                savedFirst.getId(),
                savedSecond.getId(),
                savedFirst.getUserId(),
                savedSecond.getUserId(),
                game.getId(),
                tc
        ));
        return savedFirst;
    }

    private void expireEntry(MatchmakingQueueEntry entry, boolean flush) {
        entry.setStatus(MatchmakingStatus.EXPIRED);
        MatchmakingQueueEntry saved = flush
                ? queueRepository.saveAndFlush(entry)
                : queueRepository.save(entry);
        eventPublisher.publishEvent(new MatchmakingExpiredEvent(
                saved.getId(),
                saved.getUserId(),
                saved.timeControl()
        ));
    }

    private int currentRating(Long userId, TimeControlCategory category) {
        return playerRatingRepository.findByUserIdAndCategory(userId, category)
                .map(PlayerRating::getRating)
                .orElse(PlayerRating.DEFAULT_RATING);
    }

    private MatchmakingQueueResponseDTO toResponse(MatchmakingQueueEntry entry) {
        return new MatchmakingQueueResponseDTO(
                entry.getId(),
                entry.getStatus(),
                entry.getInitialTimeSeconds(),
                entry.getIncrementSeconds(),
                entry.getTimeControlCategory(),
                entry.getRating(),
                entry.getMatchedGameId(),
                entry.getJoinedAt()
        );
    }
}
