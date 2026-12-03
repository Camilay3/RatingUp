*** Settings ***
Resource    ../resources/keywords.robot

Suite Setup    Preparar Sessoes Livro E Progresso


*** Keywords ***
Preparar Sessoes Livro E Progresso
    Autenticar Como Admin    admin_book
    ${user}=    Cadastrar E Autenticar Usuario    aluno_book
    Set Suite Variable    ${BOOK_USER}    ${user}


*** Test Cases ***
Listar paginas do livro retorna estrutura com paginas e total
    ${resp}=    GET On Session    aluno_book    /livro/paginas
    Should Be Equal As Strings    ${resp.status_code}    200
    Should Be Equal As Strings    ${resp.json()['status']}    True
    ${data}=    Set Variable    ${resp.json()['data']}
    Dictionary Should Contain Key    ${data}    pages
    Should Be True    ${data['totalPages']} > 0

Progresso inicial de novo usuario comeca no capitulo 1 subtopico 1
    ${resp}=    GET On Session    aluno_book    /progresso/disponiveis
    Should Be Equal As Strings    ${resp.status_code}    200
    ${data}=    Set Variable    ${resp.json()['data']}
    Should Be Equal As Integers    ${data['chapter']}    1
    Should Be Equal As Integers    ${data['subtopic']}    1

Atualizar progresso com fase futura inexistente retorna erro
    ${body}=    Create Dictionary    chapter=${99}    subtopic=${99}
    ${resp}=    POST On Session    aluno_book    /progresso/atualiza-fase    json=${body}    expected_status=any
    Should Be True    ${resp.status_code} in [404, 422]

Atualizar progresso da fase atual avanca e impede repetir fase concluida
    ${body}=    Create Dictionary    chapter=${1}    subtopic=${1}
    ${resp_ok}=    POST On Session    aluno_book    /progresso/atualiza-fase    json=${body}
    Should Be Equal As Strings    ${resp_ok.status_code}    200
    Should Be Equal As Strings    ${resp_ok.json()['status']}    True

    ${resp_dup}=    POST On Session    aluno_book    /progresso/atualiza-fase    json=${body}    expected_status=any
    Should Be Equal As Strings    ${resp_dup.status_code}    422
    Should Be Equal As Strings    ${resp_dup.json()['code']}    PHASE_ALREADY_COMPLETED

Consultar tipo e conteudo de subtopico existente retorna 200
    ${resp_list}=    GET On Session    admin_book    /admin/subtopicos
    Should Be Equal As Strings    ${resp_list.status_code}    200
    ${subs}=    Set Variable    ${resp_list.json()['data']}
    ${qtd}=    Get Length    ${subs}
    Should Be True    ${qtd} > 0
    ${sub_id}=    Set Variable    ${subs[0]['id']}

    ${resp_type}=    GET On Session    aluno_book    /subtopics/${sub_id}/type
    Should Be Equal As Strings    ${resp_type.status_code}    200
    Dictionary Should Contain Key    ${resp_type.json()}    type

    ${resp_content}=    GET On Session    aluno_book    /subtopics/${sub_id}/content
    Should Be Equal As Strings    ${resp_content.status_code}    200
    Should Be Equal As Strings    ${resp_content.json()['status']}    True

Consultar subtopico inexistente retorna 404
    ${resp}=    GET On Session    aluno_book    /subtopics/999999/content    expected_status=any
    Should Be Equal As Strings    ${resp.status_code}    404

Fluxo completo de pratica no tabuleiro valida lance errado e conclusao
    Set Test Variable    ${TEMP_CHAP_ID}    ${NONE}
    Set Test Variable    ${TEMP_SUB_ID}    ${NONE}
    [Teardown]    Limpar Capitulo E Subtopico Temporarios    admin_book    ${TEMP_CHAP_ID}    ${TEMP_SUB_ID}

    ${suf}=    Generate Random String    6    [NUMBERS]
    ${chap_body}=    Create Dictionary    title=Cap Board E2E ${suf}    description=Teste Robot
    ${resp_chap}=    POST On Session    admin_book    /admin/capitulos    json=${chap_body}
    Should Be Equal As Strings    ${resp_chap.status_code}    201
    ${chap_id}=    Set Variable    ${resp_chap.json()['data']['id']}
    Set Test Variable    ${TEMP_CHAP_ID}    ${chap_id}

    ${sub_body}=    Create Dictionary    chapterId=${chap_id}    title=Sub Board E2E ${suf}    type=BOARD
    ${resp_sub}=    POST On Session    admin_book    /admin/subtopicos    json=${sub_body}
    Should Be Equal As Strings    ${resp_sub.status_code}    201
    ${sub_id}=    Set Variable    ${resp_sub.json()['data']['id']}
    Set Test Variable    ${TEMP_SUB_ID}    ${sub_id}

    ${board_body}=    Create Dictionary
    ...    initialFen=7k/8/8/8/3P4/8/8/K7 w - - 0 1
    ...    solutionMoves=d4d5
    ...    practiceExplanation=Avance o peao
    ${resp_board}=    POST On Session    admin_book    /admin/licoes/${sub_id}/tabuleiros    json=${board_body}
    Should Be Equal As Strings    ${resp_board.status_code}    201

    ${start_body}=    Create Dictionary    subtopicId=${sub_id}
    ${resp_start}=    POST On Session    aluno_book    /practice-sessions/session/start    json=${start_body}
    Should Be Equal As Strings    ${resp_start.status_code}    200
    ${session_id}=    Set Variable    ${resp_start.json()['sessionId']}

    ${wrong_move}=    Create Dictionary    sessionId=${session_id}    piece=WHITE_KING    posInitial=A1    posFinal=A2
    ${resp_wrong}=    POST On Session    aluno_book    /practice-sessions/session/move    json=${wrong_move}
    Should Be Equal As Strings    ${resp_wrong.status_code}    200
    Should Be Equal As Strings    ${resp_wrong.json()['status']}    WRONG_MOVE

    ${right_move}=    Create Dictionary    sessionId=${session_id}    piece=WHITE_PAWN    posInitial=D4    posFinal=D5
    ${resp_right}=    POST On Session    aluno_book    /practice-sessions/session/move    json=${right_move}
    Should Be Equal As Strings    ${resp_right.status_code}    200
    Should Be Equal As Strings    ${resp_right.json()['status']}    COMPLETED

Fluxo completo de quiz de multipla escolha valida resposta errada e certa
    Set Test Variable    ${TEMP_CHAP_ID}    ${NONE}
    Set Test Variable    ${TEMP_SUB_ID}    ${NONE}
    [Teardown]    Limpar Capitulo E Subtopico Temporarios    admin_book    ${TEMP_CHAP_ID}    ${TEMP_SUB_ID}

    ${suf}=    Generate Random String    6    [NUMBERS]
    ${chap_body}=    Create Dictionary    title=Cap Quiz E2E ${suf}    description=Teste Robot
    ${resp_chap}=    POST On Session    admin_book    /admin/capitulos    json=${chap_body}
    Should Be Equal As Strings    ${resp_chap.status_code}    201
    ${chap_id}=    Set Variable    ${resp_chap.json()['data']['id']}
    Set Test Variable    ${TEMP_CHAP_ID}    ${chap_id}

    ${sub_body}=    Create Dictionary    chapterId=${chap_id}    title=Sub Quiz E2E ${suf}    type=MULTIPLE_CHOICE
    ${resp_sub}=    POST On Session    admin_book    /admin/subtopicos    json=${sub_body}
    Should Be Equal As Strings    ${resp_sub.status_code}    201
    ${sub_id}=    Set Variable    ${resp_sub.json()['data']['id']}
    Set Test Variable    ${TEMP_SUB_ID}    ${sub_id}

    ${opt_ok}=    Create Dictionary    optionText=Xeque-mate    isCorrect=${TRUE}
    ${opt_no}=    Create Dictionary    optionText=Empate    isCorrect=${FALSE}
    ${opts}=    Create List    ${opt_ok}    ${opt_no}
    ${q_body}=    Create Dictionary    questionText=Qual o objetivo do xadrez?    options=${opts}
    ${resp_q}=    POST On Session    admin_book    /admin/licoes/${sub_id}/questoes    json=${q_body}
    Should Be Equal As Strings    ${resp_q.status_code}    201
    ${created_opts}=    Set Variable    ${resp_q.json()['data']['options']}
    ${correct_id}=    Set Variable    ${created_opts[0]['id']}
    ${wrong_id}=    Set Variable    ${created_opts[1]['id']}

    ${resp_quiz}=    GET On Session    aluno_book    /multiple-choice/session/quiz/${sub_id}
    Should Be Equal As Strings    ${resp_quiz.status_code}    200
    ${quiz_opts}=    Get Length    ${resp_quiz.json()['options']}
    Should Be Equal As Integers    ${quiz_opts}    2

    ${ans_wrong}=    Create Dictionary    subtopicId=${sub_id}    selectedOptionId=${wrong_id}
    ${resp_ans_w}=    POST On Session    aluno_book    /multiple-choice/session/quiz/answer    json=${ans_wrong}
    Should Be Equal As Strings    ${resp_ans_w.status_code}    200
    Should Be Equal As Strings    ${resp_ans_w.json()['correct']}    False

    ${ans_right}=    Create Dictionary    subtopicId=${sub_id}    selectedOptionId=${correct_id}
    ${resp_ans_r}=    POST On Session    aluno_book    /multiple-choice/session/quiz/answer    json=${ans_right}
    Should Be Equal As Strings    ${resp_ans_r.status_code}    200
    Should Be Equal As Strings    ${resp_ans_r.json()['correct']}    True
