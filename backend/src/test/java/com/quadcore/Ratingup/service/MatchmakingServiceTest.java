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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchmakingServiceTest {

    @Mock
    private MatchmakingQueueRepository queueRepository;

    @Mock
    private PlayerRatingRepository playerRatingRepository;

    @Mock
    private GameService gameService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private MatchmakingService matchmakingService;

    @BeforeEach
    void setUp() {
        matchmakingService = new MatchmakingService(
                queueRepository, playerRatingRepository, gameService, eventPublisher);
    }

    private MatchmakingQueueEntry waitingEntry(Long id, Long userId, int rating, int initialSec, int incSec, LocalDateTime joinedAt) {
        MatchmakingQueueEntry entry = new MatchmakingQueueEntry();
        entry.setId(id);
        entry.setUserId(userId);
        entry.applyTimeControl(new TimeControlDTO(initialSec, incSec));
        entry.setRating(rating);
        entry.setStatus(MatchmakingStatus.WAITING);
        entry.setJoinedAt(joinedAt);
        return entry;
    }

    private PlayerRating ratingRecord(Long userId, TimeControlCategory cat, int rating) {
        PlayerRating pr = new PlayerRating();
        pr.setUserId(userId);
        pr.setCategory(cat);
        pr.setRating(rating);
        return pr;
    }

    @Test
    void joinQueueEnqueuesUserWhenNoCompatibleOpponentExists() {
        when(queueRepository.findByUserIdAndStatus(1L, MatchmakingStatus.WAITING)).thenReturn(Optional.empty());
        when(playerRatingRepository.findByUserIdAndCategory(1L, TimeControlCategory.RAPID))
                .thenReturn(Optional.of(ratingRecord(1L, TimeControlCategory.RAPID, 600)));
        when(queueRepository.findWaitingCandidatesForUpdate(MatchmakingStatus.WAITING, 600, 0, 1L))
                .thenReturn(List.of());
        when(queueRepository.save(any(MatchmakingQueueEntry.class))).thenAnswer(inv -> {
            MatchmakingQueueEntry e = inv.getArgument(0);
            e.setId(10L);
            return e;
        });

        MatchmakingQueueResponseDTO resp = matchmakingService.joinQueue(1L, new MatchmakingJoinRequestDTO(600, 0));

        assertEquals(10L, resp.queueEntryId());
        assertEquals(MatchmakingStatus.WAITING, resp.status());
        assertEquals(600, resp.rating());
        assertNull(resp.matchedGameId());
        verify(gameService, never()).createMatchedGame(any(), any(), any());
    }

    @Test
    void joinQueueMatchesWithCompatibleOpponentAndPublishesMatchFoundEvent() {
        MatchmakingQueueEntry opponent = waitingEntry(5L, 2L, 520, 600, 0, LocalDateTime.now().minusSeconds(5));
        Game createdGame = new Game();
        createdGame.setId(99L);

        when(queueRepository.findByUserIdAndStatus(1L, MatchmakingStatus.WAITING)).thenReturn(Optional.empty());
        when(playerRatingRepository.findByUserIdAndCategory(1L, TimeControlCategory.RAPID))
                .thenReturn(Optional.of(ratingRecord(1L, TimeControlCategory.RAPID, 500)));
        when(queueRepository.findWaitingCandidatesForUpdate(MatchmakingStatus.WAITING, 600, 0, 1L))
                .thenReturn(List.of(opponent));
        when(gameService.createMatchedGame(1L, 2L, new TimeControlDTO(600, 0))).thenReturn(createdGame);
        when(queueRepository.save(any(MatchmakingQueueEntry.class))).thenAnswer(inv -> {
            MatchmakingQueueEntry e = inv.getArgument(0);
            if (e.getId() == null) e.setId(11L);
            return e;
        });

        MatchmakingQueueResponseDTO resp = matchmakingService.joinQueue(1L, new MatchmakingJoinRequestDTO(600, 0));

        assertEquals(MatchmakingStatus.MATCHED, resp.status());
        assertEquals(99L, resp.matchedGameId());
        assertEquals(MatchmakingStatus.MATCHED, opponent.getStatus());
        assertEquals(99L, opponent.getMatchedGameId());

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertInstanceOf(MatchFoundEvent.class, eventCaptor.getValue());
        MatchFoundEvent event = (MatchFoundEvent) eventCaptor.getValue();
        assertEquals(99L, event.gameId());
        assertEquals(11L, event.firstQueueEntryId());
        assertEquals(5L, event.secondQueueEntryId());
    }

    @Test
    void joinQueueSkipsOpponentOutsideInitialEloWindow() {
        MatchmakingQueueEntry farOpponent = waitingEntry(5L, 2L, 900, 300, 0, LocalDateTime.now().minusSeconds(2));

        when(queueRepository.findByUserIdAndStatus(1L, MatchmakingStatus.WAITING)).thenReturn(Optional.empty());
        when(playerRatingRepository.findByUserIdAndCategory(1L, TimeControlCategory.BLITZ)).thenReturn(Optional.empty());
        when(queueRepository.findWaitingCandidatesForUpdate(MatchmakingStatus.WAITING, 300, 0, 1L))
                .thenReturn(List.of(farOpponent));
        when(queueRepository.save(any(MatchmakingQueueEntry.class))).thenAnswer(inv -> {
            MatchmakingQueueEntry e = inv.getArgument(0);
            e.setId(12L);
            return e;
        });

        MatchmakingQueueResponseDTO resp = matchmakingService.joinQueue(1L, new MatchmakingJoinRequestDTO(300, 0));

        assertEquals(MatchmakingStatus.WAITING, resp.status());
        assertEquals(PlayerRating.DEFAULT_RATING, resp.rating());
        verify(gameService, never()).createMatchedGame(any(), any(), any());
    }

    @Test
    void joinQueueCancelsPreviousEntryWhenTimeControlChanges() {
        MatchmakingQueueEntry previous = waitingEntry(3L, 1L, 450, 300, 0, LocalDateTime.now().minusSeconds(10));

        when(queueRepository.findByUserIdAndStatus(1L, MatchmakingStatus.WAITING)).thenReturn(Optional.of(previous));
        when(playerRatingRepository.findByUserIdAndCategory(1L, TimeControlCategory.RAPID)).thenReturn(Optional.empty());
        when(queueRepository.findWaitingCandidatesForUpdate(MatchmakingStatus.WAITING, 600, 0, 1L))
                .thenReturn(List.of());
        when(queueRepository.save(any(MatchmakingQueueEntry.class))).thenAnswer(inv -> {
            MatchmakingQueueEntry e = inv.getArgument(0);
            e.setId(15L);
            return e;
        });

        MatchmakingQueueResponseDTO resp = matchmakingService.joinQueue(1L, new MatchmakingJoinRequestDTO(600, 0));

        assertEquals(MatchmakingStatus.CANCELLED, previous.getStatus());
        verify(queueRepository).saveAndFlush(previous);
        assertEquals(MatchmakingStatus.WAITING, resp.status());
        assertEquals(600, resp.initialTimeSeconds());
    }

    @Test
    void allowedRatingDiffExpandsProgressivelyAndOpensAfter60Seconds() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 1, 16, 0, 0);

        assertEquals(150, matchmakingService.allowedRatingDiff(now, now));
        assertEquals(250, matchmakingService.allowedRatingDiff(now.minusSeconds(15), now));
        assertEquals(350, matchmakingService.allowedRatingDiff(now.minusSeconds(30), now));
        assertEquals(Integer.MAX_VALUE, matchmakingService.allowedRatingDiff(now.minusSeconds(60), now));
    }

    @Test
    void leaveQueueMarksEntryAsCancelledOrThrowsWhenAbsent() {
        MatchmakingQueueEntry entry = waitingEntry(8L, 1L, 400, 600, 0, LocalDateTime.now());
        when(queueRepository.findByUserIdAndStatus(1L, MatchmakingStatus.WAITING)).thenReturn(Optional.of(entry));

        matchmakingService.leaveQueue(1L);
        assertEquals(MatchmakingStatus.CANCELLED, entry.getStatus());
        verify(queueRepository).save(entry);

        when(queueRepository.findByUserIdAndStatus(2L, MatchmakingStatus.WAITING)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> matchmakingService.leaveQueue(2L));
    }

    @Test
    void processWaitingQueueExpiresTimedOutEntriesAndPairsExpandedWindows() {
        LocalDateTime now = LocalDateTime.now();
        MatchmakingQueueEntry expired = waitingEntry(1L, 10L, 400, 600, 0, now.minusSeconds(200));
        MatchmakingQueueEntry waiterA = waitingEntry(2L, 20L, 400, 600, 0, now.minusSeconds(70));
        MatchmakingQueueEntry waiterB = waitingEntry(3L, 30L, 1100, 600, 0, now.minusSeconds(5));

        Game createdGame = new Game();
        createdGame.setId(55L);

        when(queueRepository.findByStatusOrderByJoinedAtAsc(MatchmakingStatus.WAITING))
                .thenReturn(List.of(expired, waiterA, waiterB));
        when(gameService.createMatchedGame(20L, 30L, new TimeControlDTO(600, 0))).thenReturn(createdGame);
        when(queueRepository.save(any(MatchmakingQueueEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        int matches = matchmakingService.processWaitingQueue();

        assertEquals(1, matches);
        assertEquals(MatchmakingStatus.EXPIRED, expired.getStatus());
        assertEquals(MatchmakingStatus.MATCHED, waiterA.getStatus());
        assertEquals(MatchmakingStatus.MATCHED, waiterB.getStatus());
        assertEquals(55L, waiterA.getMatchedGameId());

        ArgumentCaptor<Object> events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(2)).publishEvent(events.capture());
        assertInstanceOf(MatchmakingExpiredEvent.class, events.getAllValues().get(0));
        assertInstanceOf(MatchFoundEvent.class, events.getAllValues().get(1));
    }

    @Test
    void getQueueStatusExpiresStaleEntryAndReturnsExpiredStatus() {
        MatchmakingQueueEntry expired = waitingEntry(4L, 1L, 400, 600, 0, LocalDateTime.now().minusSeconds(190));
        when(queueRepository.findByUserIdAndStatus(1L, MatchmakingStatus.WAITING)).thenReturn(Optional.of(expired));
        when(queueRepository.save(expired)).thenReturn(expired);

        Optional<MatchmakingQueueResponseDTO> status = matchmakingService.getQueueStatus(1L);

        assertTrue(status.isPresent());
        assertEquals(MatchmakingStatus.EXPIRED, status.get().status());
        verify(eventPublisher).publishEvent(any(MatchmakingExpiredEvent.class));
    }
}
