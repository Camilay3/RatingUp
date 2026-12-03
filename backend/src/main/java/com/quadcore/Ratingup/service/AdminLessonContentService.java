package com.quadcore.Ratingup.service;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.move.Move;
import com.quadcore.Ratingup.dto.board.AdminOptionRequestDTO;
import com.quadcore.Ratingup.dto.board.AdminOptionResponseDTO;
import com.quadcore.Ratingup.dto.board.AdminOptionUpdateRequestDTO;
import com.quadcore.Ratingup.dto.board.AdminQuestionRequestDTO;
import com.quadcore.Ratingup.dto.board.AdminQuestionResponseDTO;
import com.quadcore.Ratingup.dto.board.AdminQuestionUpdateRequestDTO;
import com.quadcore.Ratingup.dto.board.BoardContentRequestDTO;
import com.quadcore.Ratingup.dto.board.BoardContentResponseDTO;
import com.quadcore.Ratingup.dto.board.LessonContentOverviewDTO;
import com.quadcore.Ratingup.dto.board.LessonTextContentRequestDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.enums.SubtopicType;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.FieldValidationException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.model.board.MultipleChoiceOption;
import com.quadcore.Ratingup.model.board.MultipleChoiceQuestion;
import com.quadcore.Ratingup.model.book.Subtopics;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.MultipleChoiceOptionRepository;
import com.quadcore.Ratingup.repository.MultipleChoiceQuestionRepository;
import com.quadcore.Ratingup.repository.SubtopicPracticeSessionRepository;
import com.quadcore.Ratingup.repository.SubtopicsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class AdminLessonContentService {

    private static final Pattern MOVE_PATTERN = Pattern.compile("^[a-h][1-8][a-h][1-8][qrbn]?$");

    private final SubtopicsRepository subtopicsRepository;
    private final SubtopicPracticeSessionRepository subtopicPracticeSessionRepository;
    private final MultipleChoiceQuestionRepository multipleChoiceQuestionRepository;
    private final MultipleChoiceOptionRepository multipleChoiceOptionRepository;

    public AdminLessonContentService(
            SubtopicsRepository subtopicsRepository,
            SubtopicPracticeSessionRepository subtopicPracticeSessionRepository,
            MultipleChoiceQuestionRepository multipleChoiceQuestionRepository,
            MultipleChoiceOptionRepository multipleChoiceOptionRepository) {
        this.subtopicsRepository = subtopicsRepository;
        this.subtopicPracticeSessionRepository = subtopicPracticeSessionRepository;
        this.multipleChoiceQuestionRepository = multipleChoiceQuestionRepository;
        this.multipleChoiceOptionRepository = multipleChoiceOptionRepository;
    }

    // --- VISÃO GERAL E CONTEÚDO TEÓRICO ---

    @Transactional(readOnly = true)
    public LessonContentOverviewDTO getLessonContent(Long subtopicId, User adminLogado) {
        validateAdminPermission(adminLogado);

        Subtopics subtopic = findSubtopicOrThrow(subtopicId);
        return buildOverviewDTO(subtopic);
    }

    @Transactional
    public LessonContentOverviewDTO updateLessonTextContent(
            Long subtopicId,
            LessonTextContentRequestDTO dto,
            User adminLogado) {
        validateAdminPermission(adminLogado);

        Subtopics subtopic = findSubtopicOrThrow(subtopicId);
        String trimmedContent = dto.content() == null ? "" : dto.content().trim();
        if (trimmedContent.isEmpty()) {
            throw new FieldValidationException("content", "O conteúdo da lição é obrigatório");
        }

        subtopic.setContent(trimmedContent);
        Subtopics saved = subtopicsRepository.save(subtopic);
        return buildOverviewDTO(saved);
    }

    // --- CRUD DE POSIÇÕES DE TABULEIRO ---

    @Transactional(readOnly = true)
    public BoardContentResponseDTO getBoardContent(Long subtopicId, User adminLogado) {
        validateAdminPermission(adminLogado);

        Subtopics subtopic = findSubtopicOrThrow(subtopicId);
        if (!hasBoardConfigured(subtopic)) {
            throw new ResourceNotFoundException("Posição de tabuleiro não encontrada para este subtópico");
        }
        return new BoardContentResponseDTO(subtopic);
    }

    @Transactional
    public BoardContentResponseDTO createBoardContent(
            Long subtopicId,
            BoardContentRequestDTO dto,
            User adminLogado) {
        validateAdminPermission(adminLogado);

        Subtopics subtopic = findSubtopicOrThrow(subtopicId);
        if (subtopic.getType() != SubtopicType.BOARD) {
            throw new BusinessRuleViolationException("Este subtópico não é do tipo BOARD");
        }
        if (hasBoardConfigured(subtopic)) {
            throw new ConflictException("Este subtópico já possui uma posição de tabuleiro configurada");
        }

        ValidatedBoard validated = validateBoardConfiguration(
                dto.initialFen(), dto.solutionMoves(), dto.opponentMoves());

        applyBoardConfiguration(subtopic, validated, dto.practiceExplanation());
        return new BoardContentResponseDTO(subtopicsRepository.save(subtopic));
    }

    @Transactional
    public BoardContentResponseDTO updateBoardContent(
            Long subtopicId,
            BoardContentRequestDTO dto,
            User adminLogado) {
        validateAdminPermission(adminLogado);

        Subtopics subtopic = findSubtopicOrThrow(subtopicId);
        if (subtopic.getType() != SubtopicType.BOARD) {
            throw new BusinessRuleViolationException("Este subtópico não é do tipo BOARD");
        }
        if (!hasBoardConfigured(subtopic)) {
            throw new ResourceNotFoundException("Posição de tabuleiro não encontrada para este subtópico");
        }

        ValidatedBoard validated = validateBoardConfiguration(
                dto.initialFen(), dto.solutionMoves(), dto.opponentMoves());

        applyBoardConfiguration(subtopic, validated, dto.practiceExplanation());
        Subtopics saved = subtopicsRepository.save(subtopic);
        subtopicPracticeSessionRepository.deleteBySubtopicId(subtopicId);
        return new BoardContentResponseDTO(saved);
    }

    @Transactional
    public void deleteBoardContent(Long subtopicId, User adminLogado) {
        validateAdminPermission(adminLogado);

        Subtopics subtopic = findSubtopicOrThrow(subtopicId);
        if (!hasBoardConfigured(subtopic)) {
            throw new ResourceNotFoundException("Posição de tabuleiro não encontrada para este subtópico");
        }

        subtopicPracticeSessionRepository.deleteBySubtopicId(subtopicId);
        subtopic.setInitialFen(null);
        subtopic.setSolutionMoves(null);
        subtopic.setOpponentMoves(null);
        subtopic.setPracticeExplanation(null);
        subtopicsRepository.save(subtopic);
    }

    // --- CRUD DE QUESTÕES DE MÚLTIPLA ESCOLHA ---

    @Transactional(readOnly = true)
    public AdminQuestionResponseDTO getQuestion(Long subtopicId, User adminLogado) {
        validateAdminPermission(adminLogado);
        ensureSubtopicExists(subtopicId);

        MultipleChoiceQuestion question = multipleChoiceQuestionRepository.findBySubtopicId(subtopicId)
                .orElseThrow(() -> new ResourceNotFoundException("Questão não encontrada para este subtópico"));

        return buildQuestionResponseDTO(question);
    }

    @Transactional
    public AdminQuestionResponseDTO createQuestion(
            Long subtopicId,
            AdminQuestionRequestDTO dto,
            User adminLogado) {
        validateAdminPermission(adminLogado);

        Subtopics subtopic = findSubtopicOrThrow(subtopicId);
        if (subtopic.getType() != SubtopicType.MULTIPLE_CHOICE) {
            throw new BusinessRuleViolationException("Este subtópico não é do tipo MULTIPLE_CHOICE");
        }
        if (multipleChoiceQuestionRepository.findBySubtopicId(subtopicId).isPresent()) {
            throw new ConflictException("Este subtópico já possui uma questão cadastrada");
        }

        String trimmedQuestion = dto.questionText() == null ? "" : dto.questionText().trim();
        if (trimmedQuestion.isEmpty()) {
            throw new FieldValidationException("questionText", "O enunciado da questão é obrigatório");
        }

        List<AdminOptionRequestDTO> initialOptions = dto.options();
        if (initialOptions != null && !initialOptions.isEmpty()) {
            validateInitialOptions(initialOptions);
        }

        MultipleChoiceQuestion question = new MultipleChoiceQuestion();
        question.setSubtopic(subtopic);
        question.setQuestionText(trimmedQuestion);
        MultipleChoiceQuestion savedQuestion = multipleChoiceQuestionRepository.save(question);

        List<AdminOptionResponseDTO> optionResponses = List.of();
        if (initialOptions != null && !initialOptions.isEmpty()) {
            List<MultipleChoiceOption> entities = initialOptions.stream()
                    .map(optDto -> {
                        MultipleChoiceOption option = new MultipleChoiceOption();
                        option.setQuestion(savedQuestion);
                        option.setOptionText(optDto.optionText().trim());
                        option.setIsCorrect(optDto.isCorrect());
                        return option;
                    })
                    .toList();

            List<MultipleChoiceOption> savedOptions = multipleChoiceOptionRepository.saveAll(entities);
            optionResponses = savedOptions.stream()
                    .map(AdminOptionResponseDTO::new)
                    .toList();
        }

        return new AdminQuestionResponseDTO(
                savedQuestion.getId(),
                subtopicId,
                savedQuestion.getQuestionText(),
                optionResponses);
    }

    @Transactional
    public AdminQuestionResponseDTO updateQuestion(
            Long subtopicId,
            Long questionId,
            AdminQuestionUpdateRequestDTO dto,
            User adminLogado) {
        validateAdminPermission(adminLogado);

        MultipleChoiceQuestion question = findQuestionForSubtopicOrThrow(subtopicId, questionId);
        String trimmedQuestion = dto.questionText() == null ? "" : dto.questionText().trim();
        if (trimmedQuestion.isEmpty()) {
            throw new FieldValidationException("questionText", "O enunciado da questão é obrigatório");
        }

        question.setQuestionText(trimmedQuestion);
        MultipleChoiceQuestion savedQuestion = multipleChoiceQuestionRepository.save(question);
        return buildQuestionResponseDTO(savedQuestion);
    }

    @Transactional
    public void deleteQuestion(Long subtopicId, Long questionId, User adminLogado) {
        validateAdminPermission(adminLogado);

        findQuestionForSubtopicOrThrow(subtopicId, questionId);
        multipleChoiceOptionRepository.deleteByQuestionId(questionId);
        multipleChoiceQuestionRepository.deleteBySubtopicId(subtopicId);
    }

    // --- CRUD DE OPÇÕES DE RESPOSTA ---

    @Transactional(readOnly = true)
    public List<AdminOptionResponseDTO> listOptions(Long subtopicId, Long questionId, User adminLogado) {
        validateAdminPermission(adminLogado);
        findQuestionForSubtopicOrThrow(subtopicId, questionId);

        return multipleChoiceOptionRepository.findByQuestionIdOrderByIdAsc(questionId)
                .stream()
                .map(AdminOptionResponseDTO::new)
                .toList();
    }

    @Transactional
    public AdminOptionResponseDTO createOption(
            Long subtopicId,
            Long questionId,
            AdminOptionRequestDTO dto,
            User adminLogado) {
        validateAdminPermission(adminLogado);

        MultipleChoiceQuestion question = findQuestionForSubtopicOrThrow(subtopicId, questionId);
        String trimmedText = dto.optionText() == null ? "" : dto.optionText().trim();
        if (trimmedText.isEmpty()) {
            throw new FieldValidationException("optionText", "O texto da opção é obrigatório");
        }
        if (dto.isCorrect() == null) {
            throw new FieldValidationException("isCorrect", "A indicação de resposta correta é obrigatória");
        }

        if (multipleChoiceOptionRepository.existsByQuestionIdAndOptionTextIgnoreCase(questionId, trimmedText)) {
            throw new ConflictException("Já existe uma opção com este texto nesta questão");
        }
        if (Boolean.TRUE.equals(dto.isCorrect())
                && multipleChoiceOptionRepository.existsByQuestionIdAndIsCorrectTrue(questionId)) {
            throw new BusinessRuleViolationException("A questão já possui uma opção marcada como correta");
        }

        MultipleChoiceOption option = new MultipleChoiceOption();
        option.setQuestion(question);
        option.setOptionText(trimmedText);
        option.setIsCorrect(dto.isCorrect());

        return new AdminOptionResponseDTO(multipleChoiceOptionRepository.save(option));
    }

    @Transactional
    public AdminOptionResponseDTO updateOption(
            Long subtopicId,
            Long questionId,
            Long optionId,
            AdminOptionUpdateRequestDTO dto,
            User adminLogado) {
        validateAdminPermission(adminLogado);
        findQuestionForSubtopicOrThrow(subtopicId, questionId);

        MultipleChoiceOption option = findOptionForQuestionOrThrow(questionId, optionId);

        if (dto.optionText() != null) {
            String trimmedText = dto.optionText().trim();
            if (trimmedText.isEmpty()) {
                throw new FieldValidationException("optionText", "O texto da opção não pode ser vazio");
            }
            if (multipleChoiceOptionRepository.existsByQuestionIdAndOptionTextIgnoreCaseAndIdNot(
                    questionId, trimmedText, optionId)) {
                throw new ConflictException("Já existe uma opção com este texto nesta questão");
            }
            option.setOptionText(trimmedText);
        }

        if (dto.isCorrect() != null) {
            if (Boolean.TRUE.equals(dto.isCorrect())
                    && multipleChoiceOptionRepository.existsByQuestionIdAndIsCorrectTrueAndIdNot(
                            questionId, optionId)) {
                throw new BusinessRuleViolationException("A questão já possui outra opção marcada como correta");
            }
            option.setIsCorrect(dto.isCorrect());
        }

        return new AdminOptionResponseDTO(multipleChoiceOptionRepository.save(option));
    }

    @Transactional
    public void deleteOption(Long subtopicId, Long questionId, Long optionId, User adminLogado) {
        validateAdminPermission(adminLogado);
        findQuestionForSubtopicOrThrow(subtopicId, questionId);

        MultipleChoiceOption option = findOptionForQuestionOrThrow(questionId, optionId);

        if (multipleChoiceOptionRepository.countByQuestionId(questionId) <= 2) {
            throw new BusinessRuleViolationException("A questão deve manter ao menos 2 opções de resposta");
        }
        if (Boolean.TRUE.equals(option.getIsCorrect())) {
            throw new BusinessRuleViolationException(
                    "Não é possível excluir a opção correta; marque outra opção como correta antes de excluí-la");
        }

        multipleChoiceOptionRepository.delete(option);
    }

    // --- HELPERS ---

    private LessonContentOverviewDTO buildOverviewDTO(Subtopics subtopic) {
        BoardContentResponseDTO boardDTO = hasBoardConfigured(subtopic)
                ? new BoardContentResponseDTO(subtopic)
                : null;

        AdminQuestionResponseDTO questionDTO = multipleChoiceQuestionRepository.findBySubtopicId(subtopic.getId())
                .map(this::buildQuestionResponseDTO)
                .orElse(null);

        return new LessonContentOverviewDTO(
                subtopic.getId(),
                subtopic.getTitle(),
                subtopic.getType(),
                subtopic.getContent(),
                boardDTO,
                questionDTO);
    }

    private AdminQuestionResponseDTO buildQuestionResponseDTO(MultipleChoiceQuestion question) {
        List<AdminOptionResponseDTO> options = multipleChoiceOptionRepository
                .findByQuestionIdOrderByIdAsc(question.getId())
                .stream()
                .map(AdminOptionResponseDTO::new)
                .toList();

        return new AdminQuestionResponseDTO(
                question.getId(),
                question.getSubtopic().getId(),
                question.getQuestionText(),
                options);
    }

    private boolean hasBoardConfigured(Subtopics subtopic) {
        return subtopic.getInitialFen() != null && !subtopic.getInitialFen().isBlank();
    }

    private void applyBoardConfiguration(
            Subtopics subtopic,
            ValidatedBoard validated,
            String practiceExplanation) {
        subtopic.setInitialFen(validated.initialFen());
        subtopic.setSolutionMoves(validated.solutionMoves());
        subtopic.setOpponentMoves(validated.opponentMoves());
        subtopic.setPracticeExplanation(
                practiceExplanation != null && !practiceExplanation.isBlank()
                        ? practiceExplanation.trim()
                        : null);
    }

    private ValidatedBoard validateBoardConfiguration(
            String initialFen,
            String solutionMoves,
            String opponentMoves) {
        String trimmedFen = initialFen == null ? "" : initialFen.trim();
        if (trimmedFen.isEmpty()) {
            throw new FieldValidationException("initialFen", "O FEN inicial é obrigatório");
        }

        Board board = new Board();
        try {
            board.loadFromFen(trimmedFen);
        } catch (Exception ex) {
            throw new FieldValidationException("initialFen", "FEN inválido para o tabuleiro de xadrez");
        }

        List<String> solutionList = parseMoveList(solutionMoves, "solutionMoves", true);
        List<String> opponentList = parseMoveList(opponentMoves, "opponentMoves", false);

        if (opponentList.size() > Math.max(0, solutionList.size() - 1)) {
            throw new BusinessRuleViolationException(
                    "A quantidade de movimentos do oponente não pode exceder a quantidade de respostas esperadas");
        }

        for (int i = 0; i < solutionList.size(); i++) {
            String sol = solutionList.get(i);
            Move legalSol = findMatchingLegalMove(board, sol);
            if (legalSol == null) {
                throw new BusinessRuleViolationException(
                        "Movimento de solução ilegal na posição do tabuleiro: " + sol);
            }
            board.doMove(legalSol);

            if (i < opponentList.size()) {
                String opp = opponentList.get(i);
                Move legalOpp = findMatchingLegalMove(board, opp);
                if (legalOpp == null) {
                    throw new BusinessRuleViolationException(
                            "Movimento do oponente ilegal na posição do tabuleiro: " + opp);
                }
                board.doMove(legalOpp);
            }
        }

        String normalizedSolution = String.join(",", solutionList);
        String normalizedOpponent = opponentList.isEmpty() ? null : String.join(",", opponentList);

        return new ValidatedBoard(trimmedFen, normalizedSolution, normalizedOpponent);
    }

    private List<String> parseMoveList(String rawMoves, String fieldName, boolean required) {
        if (rawMoves == null || rawMoves.isBlank()) {
            if (required) {
                throw new FieldValidationException(fieldName, "Os movimentos de solução são obrigatórios");
            }
            return List.of();
        }

        String[] tokens = rawMoves.split(",");
        List<String> result = new ArrayList<>(tokens.length);
        for (String token : tokens) {
            String move = token.trim().toLowerCase(Locale.ROOT);
            if (!MOVE_PATTERN.matcher(move).matches()) {
                throw new FieldValidationException(fieldName, "Formato de movimento inválido: " + token.trim());
            }
            result.add(move);
        }
        return result;
    }

    private Move findMatchingLegalMove(Board board, String moveNotation) {
        for (Move legal : board.legalMoves()) {
            String legalStr = legal.toString().toLowerCase(Locale.ROOT);
            if (legalStr.equals(moveNotation) || legalStr.startsWith(moveNotation)) {
                return legal;
            }
        }
        return null;
    }

    private void validateInitialOptions(List<AdminOptionRequestDTO> options) {
        if (options.size() < 2) {
            throw new BusinessRuleViolationException("Uma questão deve possuir ao menos 2 opções de resposta");
        }

        Set<String> normalizedTexts = new HashSet<>();
        int correctCount = 0;
        for (AdminOptionRequestDTO opt : options) {
            String text = opt.optionText() == null ? "" : opt.optionText().trim();
            if (text.isEmpty()) {
                throw new FieldValidationException("options", "O texto da opção não pode ser vazio");
            }
            if (opt.isCorrect() == null) {
                throw new FieldValidationException("options", "A indicação de resposta correta é obrigatória");
            }
            if (!normalizedTexts.add(text.toLowerCase(Locale.ROOT))) {
                throw new BusinessRuleViolationException("Não são permitidas opções com texto duplicado");
            }
            if (Boolean.TRUE.equals(opt.isCorrect())) {
                correctCount++;
            }
        }

        if (correctCount != 1) {
            throw new BusinessRuleViolationException("A questão deve possuir exatamente uma opção correta");
        }
    }

    private Subtopics findSubtopicOrThrow(Long subtopicId) {
        return subtopicsRepository.findById(subtopicId)
                .orElseThrow(() -> new ResourceNotFoundException("Subtópico não encontrado"));
    }

    private void ensureSubtopicExists(Long subtopicId) {
        if (!subtopicsRepository.existsById(subtopicId)) {
            throw new ResourceNotFoundException("Subtópico não encontrado");
        }
    }

    private MultipleChoiceQuestion findQuestionForSubtopicOrThrow(Long subtopicId, Long questionId) {
        ensureSubtopicExists(subtopicId);
        MultipleChoiceQuestion question = multipleChoiceQuestionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Questão não encontrada"));

        if (question.getSubtopic() == null || !question.getSubtopic().getId().equals(subtopicId)) {
            throw new BusinessRuleViolationException("Questão não pertence a este subtópico");
        }
        return question;
    }

    private MultipleChoiceOption findOptionForQuestionOrThrow(Long questionId, Long optionId) {
        MultipleChoiceOption option = multipleChoiceOptionRepository.findById(optionId)
                .orElseThrow(() -> new ResourceNotFoundException("Opção não encontrada"));

        if (option.getQuestion() == null || !option.getQuestion().getId().equals(questionId)) {
            throw new BusinessRuleViolationException("Opção não pertence a esta questão");
        }
        return option;
    }

    private void validateAdminPermission(User adminLogado) {
        if (adminLogado == null || adminLogado.getRole() != Roles.ADMIN) {
            throw new UnauthorizedOperationException("Apenas administradores podem realizar esta operação");
        }
        if (!adminLogado.isEnabled() || !adminLogado.isAccountNonLocked()) {
            throw new UnauthorizedOperationException("Conta administrativa inativa ou bloqueada");
        }
    }

    private record ValidatedBoard(String initialFen, String solutionMoves, String opponentMoves) {
    }
}
