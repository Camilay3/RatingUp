package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.exception.*;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;
import com.quadcore.Ratingup.dto.board.*;
import com.quadcore.Ratingup.enums.BoardStatus;
import com.quadcore.Ratingup.event.BoardPracticeCompletedEvent;
import com.quadcore.Ratingup.event.TacticalMoveEvent;
import com.quadcore.Ratingup.mapper.SubtopicPracticeSessionMapper;
import com.quadcore.Ratingup.model.board.SubtopicPracticeSession;
import com.quadcore.Ratingup.model.book.Subtopics;
import com.quadcore.Ratingup.repository.SubtopicPracticeSessionRepository;
import com.quadcore.Ratingup.repository.SubtopicsRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SubtopicPracticeSessionService {

    private final SubtopicsRepository subtopicsRepository;

    private final SubtopicPracticeSessionRepository subtopicPracticeSessionRepository;

    private final ApplicationEventPublisher applicationEventPublisher;

    public SubtopicPracticeSessionResponseDTO startSession(Long userId, Long subtopicId) {
        Subtopics subtopic = subtopicsRepository.findById(subtopicId)
                .orElseThrow(() -> new EntityNotFoundException("Subtópico não encontrado"));

        subtopicPracticeSessionRepository
                .findByUserIdAndSubtopicId(userId, subtopicId)
                .ifPresent(subtopicPracticeSessionRepository::delete);

        SubtopicPracticeSession session = SubtopicPracticeSessionMapper.toNewSession(userId, subtopicId, subtopic);

        return SubtopicPracticeSessionMapper.toDTO(subtopicPracticeSessionRepository.save(session), subtopic);
    }

    public SubtopicPracticeSessionResponseDTO performMovement(SubtopicPracticeSessionRequestDTO moveDto) {
        SubtopicPracticeSession session = subtopicPracticeSessionRepository.findById(moveDto.sessionId())
                .orElseThrow(() -> new EntityNotFoundException("Sessão não encontrada"));

        Subtopics subtopic = subtopicsRepository.findById(session.getSubtopicId())
                .orElseThrow(() -> new EntityNotFoundException("Subtópico não encontrado"));

        Board board = new Board();
        board.loadFromFen(session.getCurrentFen());

        Move move = new Move(moveDto.posInitial(), moveDto.posFinal(), moveDto.piece());

        //transforma ambas sequencias de jogada em lista pra comparar
        String moveNotation = moveDto.posInitial().toString().toLowerCase()
                + moveDto.posFinal().toString().toLowerCase();

        if (!board.legalMoves().stream().anyMatch(m -> m.toString().startsWith(moveNotation))) {
            throw new IllegalArgumentException("Movimento inválido!");
        }
        board.doMove(move);


        String movesPlayed = session.getMovesPlayed() == null
                ? moveNotation
                : session.getMovesPlayed() + "," + moveNotation;
        session.setMovesPlayed(movesPlayed);

        List<String> solution = Arrays.asList(subtopic.getSolutionMoves().split(","));
        List<String> played = Arrays.asList(movesPlayed.split(","));

        // Movimento errado,reinicia
        if (!solution.get(played.size() - 1).equals(played.get(played.size() - 1))) {
            session.setCurrentFen(subtopic.getInitialFen());
            session.setMovesPlayed(null);
            session.setStatus(BoardStatus.WRONG_MOVE);
            return SubtopicPracticeSessionMapper.toDTO(subtopicPracticeSessionRepository.save(session), subtopic);
        }

        if (TacticalPatternDetector.isFork(board, move)) {
            applicationEventPublisher.publishEvent(new TacticalMoveEvent(session.getUserId(), true));
        }

        // Sequência completa,sucesso
        if (played.equals(solution)) {
            boolean alreadyCompleted = session.getStatus() == BoardStatus.COMPLETED;
            session.setCurrentFen(board.getFen());
            session.setStatus(BoardStatus.COMPLETED);
            SubtopicPracticeSession saved = subtopicPracticeSessionRepository.save(session);
            if (!alreadyCompleted) {
                applicationEventPublisher.publishEvent(
                        new BoardPracticeCompletedEvent(session.getUserId(), session.getSubtopicId()));
            }
            return SubtopicPracticeSessionMapper.toDTO(saved, subtopic);
        }

        // Movimento correto, sequência ainda não terminou

        int opponentMoveIndex = played.size() - 1;
        executeOpponentMoveIfExists(board, subtopic, opponentMoveIndex);


        session.setCurrentFen(board.getFen());
        session.setStatus(BoardStatus.valueOf(checkStatus(board)));
        return SubtopicPracticeSessionMapper.toDTO(subtopicPracticeSessionRepository.save(session), subtopic);
    }

    private String checkStatus(Board board) {
        if (board.isMated()) {
            return BoardStatus.CHECKMATE.name();
        } else if (board.isDraw()) {
            return BoardStatus.DRAW.name();
        } else if (board.isKingAttacked()) {
            return BoardStatus.CHECK.name();
        } else {
            return BoardStatus.NORMAL.name();
        }
    }

    public SubtopicTypeResponseDto getSubtopicType(Long subtopicId) {
        Subtopics subtopic = subtopicsRepository.findById(subtopicId).orElseThrow(()->new ResourceNotFoundException("subtópico não encontrado"));
        return new SubtopicTypeResponseDto(subtopicId,subtopic.getType());
    }

    private void executeOpponentMoveIfExists(Board board, Subtopics subtopic, int index) {
        if (subtopic.getOpponentMoves() == null || subtopic.getOpponentMoves().isBlank()) return;

        String[] opponentMoves = subtopic.getOpponentMoves().split(",");
        if (index >= opponentMoves.length) return;

        String notation = opponentMoves[index].trim();
        Square from = Square.fromValue(notation.substring(0, 2).toUpperCase());
        Square to   = Square.fromValue(notation.substring(2, 4).toUpperCase());

        Move move = new Move(from, to);
        if (board.legalMoves().contains(move)) {
            board.doMove(move);
        }
    }
}