*** Settings ***
Resource    ../resources/keywords.robot

Suite Setup    Preparar Ambiente Administrativo


*** Keywords ***
Preparar Ambiente Administrativo
    Autenticar Como Admin    adm
    Criar Sessao API    alvo_pub
    ${alvo}=    Cadastrar Usuario Aleatorio    alvo_pub
    Set Suite Variable    ${ALVO_USER}    ${alvo}


*** Test Cases ***
Admin consulta seus proprios dados em admin me
    ${resp}=    GET On Session    adm    /admin/me
    Should Be Equal As Strings    ${resp.status_code}    200
    Should Be Equal As Strings    ${resp.json()['status']}    True
    ${data}=    Set Variable    ${resp.json()['data']}
    Should Be Equal As Strings    ${data['role']}    ADMIN
    Set Suite Variable    ${ADMIN_ID}    ${data['id']}

Admin lista contas e busca usuario por ID e trata inexistente
    ${resp_list}=    GET On Session    adm    /admin/contas/listar
    Should Be Equal As Strings    ${resp_list.status_code}    200
    Should Be Equal As Strings    ${resp_list.json()['status']}    True

    ${uid}=    Set Variable    ${ALVO_USER['id']}
    ${resp_one}=    GET On Session    adm    /admin/contas/buscar/${uid}
    Should Be Equal As Strings    ${resp_one.status_code}    200
    Should Be Equal As Strings    ${resp_one.json()['data']['email']}    ${ALVO_USER['email']}

    ${resp_404}=    GET On Session    adm    /admin/contas/buscar/999999    expected_status=any
    Should Be Equal As Strings    ${resp_404.status_code}    404

Admin atualiza dados de usuario existente
    ${uid}=    Set Variable    ${ALVO_USER['id']}
    ${suf}=    Generate Random String    6    [NUMBERS]
    ${novo_nome}=    Set Variable    Alvo Editado ${suf}
    ${body}=    Create Dictionary
    ...    name=${novo_nome}
    ...    nickname=${ALVO_USER['nickname']}
    ...    email=${ALVO_USER['email']}
    ...    telefone=85977776666
    ${resp}=    PUT On Session    adm    /admin/contas/${uid}    json=${body}
    Should Be Equal As Strings    ${resp.status_code}    200
    Should Be Equal As Strings    ${resp.json()['data']['name']}    ${novo_nome}

Admin bloqueia e desbloqueia usuario controlando acesso ao login
    ${uid}=    Set Variable    ${ALVO_USER['id']}
    ${blk_body}=    Create Dictionary    blocked=${TRUE}
    ${resp_blk}=    PATCH On Session    adm    /admin/contas/${uid}/bloqueio    json=${blk_body}
    Should Be Equal As Strings    ${resp_blk.status_code}    200
    Should Be Equal As Strings    ${resp_blk.json()['data']['blocked']}    True

    Criar Sessao API    alvo_chk
    ${login_body}=    Create Dictionary    email=${ALVO_USER['email']}    password=${ALVO_USER['password']}
    ${resp_denied}=    POST On Session    alvo_chk    /auth/login    json=${login_body}    expected_status=any
    Should Be True    ${resp_denied.status_code} >= 400

    ${unblk_body}=    Create Dictionary    blocked=${FALSE}
    ${resp_unblk}=    PATCH On Session    adm    /admin/contas/${uid}/bloqueio    json=${unblk_body}
    Should Be Equal As Strings    ${resp_unblk.status_code}    200
    Should Be Equal As Strings    ${resp_unblk.json()['data']['blocked']}    False

    ${resp_ok}=    POST On Session    alvo_chk    /auth/login    json=${login_body}
    Should Be Equal As Strings    ${resp_ok.status_code}    200

Admin altera permissao de usuario entre ADMIN e USER
    ${uid}=    Set Variable    ${ALVO_USER['id']}
    ${to_admin}=    Create Dictionary    role=ADMIN
    ${resp_up}=    PATCH On Session    adm    /admin/contas/${uid}/role    json=${to_admin}
    Should Be Equal As Strings    ${resp_up.status_code}    200
    Should Be Equal As Strings    ${resp_up.json()['data']['role']}    ADMIN

    ${to_user}=    Create Dictionary    role=USER
    ${resp_down}=    PATCH On Session    adm    /admin/contas/${uid}/role    json=${to_user}
    Should Be Equal As Strings    ${resp_down.status_code}    200
    Should Be Equal As Strings    ${resp_down.json()['data']['role']}    USER

Admin desativa e reativa conta via soft delete
    ${uid}=    Set Variable    ${ALVO_USER['id']}
    ${resp_del}=    DELETE On Session    adm    /admin/contas/${uid}
    Should Be Equal As Strings    ${resp_del.status_code}    200
    Should Be Equal As Strings    ${resp_del.json()['data']['active']}    False

    ${resp_reat}=    PATCH On Session    adm    /admin/contas/${uid}/reativar
    Should Be Equal As Strings    ${resp_reat.status_code}    200
    Should Be Equal As Strings    ${resp_reat.json()['data']['active']}    True

Admin nao pode desativar ou bloquear a propria conta
    ${resp_del}=    DELETE On Session    adm    /admin/contas/${ADMIN_ID}    expected_status=any
    Should Be Equal As Strings    ${resp_del.status_code}    422

    ${blk_body}=    Create Dictionary    blocked=${TRUE}
    ${resp_blk}=    PATCH On Session    adm    /admin/contas/${ADMIN_ID}/bloqueio    json=${blk_body}    expected_status=any
    Should Be Equal As Strings    ${resp_blk.status_code}    422

Admin realiza CRUD completo de capitulo
    Set Test Variable    ${TEMP_CHAP_ID}    ${NONE}
    [Teardown]    Limpar Capitulo E Subtopico Temporarios    adm    ${TEMP_CHAP_ID}

    ${suf}=    Generate Random String    6    [NUMBERS]
    ${create_body}=    Create Dictionary    title=Capitulo CRUD ${suf}    description=Descricao inicial
    ${resp_create}=    POST On Session    adm    /admin/capitulos    json=${create_body}
    Should Be Equal As Strings    ${resp_create.status_code}    201
    ${cid}=    Set Variable    ${resp_create.json()['data']['id']}
    Set Test Variable    ${TEMP_CHAP_ID}    ${cid}

    ${resp_get}=    GET On Session    adm    /admin/capitulos/${cid}
    Should Be Equal As Strings    ${resp_get.status_code}    200

    ${upd_body}=    Create Dictionary    title=Capitulo Editado ${suf}    description=Descricao atualizada
    ${resp_upd}=    PUT On Session    adm    /admin/capitulos/${cid}    json=${upd_body}
    Should Be Equal As Strings    ${resp_upd.status_code}    200
    Should Be Equal As Strings    ${resp_upd.json()['data']['title']}    Capitulo Editado ${suf}

    ${resp_del}=    DELETE On Session    adm    /admin/capitulos/${cid}
    Should Be Equal As Strings    ${resp_del.status_code}    200
    Set Test Variable    ${TEMP_CHAP_ID}    ${NONE}

Admin impede exclusao de capitulo com subtopicos vinculados
    Set Test Variable    ${TEMP_CHAP_ID}    ${NONE}
    Set Test Variable    ${TEMP_SUB_ID}    ${NONE}
    [Teardown]    Limpar Capitulo E Subtopico Temporarios    adm    ${TEMP_CHAP_ID}    ${TEMP_SUB_ID}

    ${suf}=    Generate Random String    6    [NUMBERS]
    ${chap_body}=    Create Dictionary    title=Cap Vinculo ${suf}    description=Com subtopico
    ${resp_chap}=    POST On Session    adm    /admin/capitulos    json=${chap_body}
    Should Be Equal As Strings    ${resp_chap.status_code}    201
    ${cid}=    Set Variable    ${resp_chap.json()['data']['id']}
    Set Test Variable    ${TEMP_CHAP_ID}    ${cid}

    ${sub_body}=    Create Dictionary    chapterId=${cid}    title=Sub Vinculo ${suf}    type=BOARD
    ${resp_sub}=    POST On Session    adm    /admin/subtopicos    json=${sub_body}
    Should Be Equal As Strings    ${resp_sub.status_code}    201
    ${sid}=    Set Variable    ${resp_sub.json()['data']['id']}
    Set Test Variable    ${TEMP_SUB_ID}    ${sid}

    ${resp_block}=    DELETE On Session    adm    /admin/capitulos/${cid}    expected_status=any
    Should Be Equal As Strings    ${resp_block.status_code}    422

    ${resp_del_sub}=    DELETE On Session    adm    /admin/subtopicos/${sid}
    Should Be Equal As Strings    ${resp_del_sub.status_code}    200
    Set Test Variable    ${TEMP_SUB_ID}    ${NONE}

    ${resp_del_chap}=    DELETE On Session    adm    /admin/capitulos/${cid}
    Should Be Equal As Strings    ${resp_del_chap.status_code}    200
    Set Test Variable    ${TEMP_CHAP_ID}    ${NONE}

Admin gerencia conteudo teorico e tabuleiro de licao BOARD
    Set Test Variable    ${TEMP_CHAP_ID}    ${NONE}
    Set Test Variable    ${TEMP_SUB_ID}    ${NONE}
    [Teardown]    Limpar Capitulo E Subtopico Temporarios    adm    ${TEMP_CHAP_ID}    ${TEMP_SUB_ID}

    ${suf}=    Generate Random String    6    [NUMBERS]
    ${chap_body}=    Create Dictionary    title=Cap Licao Board ${suf}    description=Teste licao
    ${resp_chap}=    POST On Session    adm    /admin/capitulos    json=${chap_body}
    Should Be Equal As Strings    ${resp_chap.status_code}    201
    ${cid}=    Set Variable    ${resp_chap.json()['data']['id']}
    Set Test Variable    ${TEMP_CHAP_ID}    ${cid}

    ${sub_body}=    Create Dictionary    chapterId=${cid}    title=Sub Licao Board ${suf}    type=BOARD
    ${resp_sub}=    POST On Session    adm    /admin/subtopicos    json=${sub_body}
    Should Be Equal As Strings    ${resp_sub.status_code}    201
    ${sid}=    Set Variable    ${resp_sub.json()['data']['id']}
    Set Test Variable    ${TEMP_SUB_ID}    ${sid}

    ${txt_body}=    Create Dictionary    content=<p>Teoria Robot</p>
    ${resp_txt}=    PUT On Session    adm    /admin/licoes/${sid}/conteudo    json=${txt_body}
    Should Be Equal As Strings    ${resp_txt.status_code}    200

    ${board_body}=    Create Dictionary
    ...    initialFen=7k/8/8/8/3P4/8/8/K7 w - - 0 1
    ...    solutionMoves=d4d5
    ...    practiceExplanation=Avance o peao
    ${resp_create}=    POST On Session    adm    /admin/licoes/${sid}/tabuleiros    json=${board_body}
    Should Be Equal As Strings    ${resp_create.status_code}    201

    ${resp_get}=    GET On Session    adm    /admin/licoes/${sid}
    Should Be Equal As Strings    ${resp_get.status_code}    200
    Should Be Equal As Strings    ${resp_get.json()['data']['content']}    <p>Teoria Robot</p>

    ${upd_board}=    Create Dictionary
    ...    initialFen=7k/8/8/8/3P4/8/8/K7 w - - 0 1
    ...    solutionMoves=d4d5
    ...    practiceExplanation=Explicacao atualizada
    ${resp_upd}=    PUT On Session    adm    /admin/licoes/${sid}/tabuleiros    json=${upd_board}
    Should Be Equal As Strings    ${resp_upd.status_code}    200

    ${resp_del}=    DELETE On Session    adm    /admin/licoes/${sid}/tabuleiros
    Should Be Equal As Strings    ${resp_del.status_code}    200

Admin gerencia questao e opcoes de licao MULTIPLE_CHOICE
    Set Test Variable    ${TEMP_CHAP_ID}    ${NONE}
    Set Test Variable    ${TEMP_SUB_ID}    ${NONE}
    [Teardown]    Limpar Capitulo E Subtopico Temporarios    adm    ${TEMP_CHAP_ID}    ${TEMP_SUB_ID}

    ${suf}=    Generate Random String    6    [NUMBERS]
    ${chap_body}=    Create Dictionary    title=Cap Licao Quiz ${suf}    description=Teste quiz
    ${resp_chap}=    POST On Session    adm    /admin/capitulos    json=${chap_body}
    Should Be Equal As Strings    ${resp_chap.status_code}    201
    ${cid}=    Set Variable    ${resp_chap.json()['data']['id']}
    Set Test Variable    ${TEMP_CHAP_ID}    ${cid}

    ${sub_body}=    Create Dictionary    chapterId=${cid}    title=Sub Licao Quiz ${suf}    type=MULTIPLE_CHOICE
    ${resp_sub}=    POST On Session    adm    /admin/subtopicos    json=${sub_body}
    Should Be Equal As Strings    ${resp_sub.status_code}    201
    ${sid}=    Set Variable    ${resp_sub.json()['data']['id']}
    Set Test Variable    ${TEMP_SUB_ID}    ${sid}

    ${o1}=    Create Dictionary    optionText=Cavalo    isCorrect=${TRUE}
    ${o2}=    Create Dictionary    optionText=Bispo    isCorrect=${FALSE}
    ${opts}=    Create List    ${o1}    ${o2}
    ${q_body}=    Create Dictionary    questionText=Qual peca salta?    options=${opts}
    ${resp_q}=    POST On Session    adm    /admin/licoes/${sid}/questoes    json=${q_body}
    Should Be Equal As Strings    ${resp_q.status_code}    201
    ${q_id}=    Set Variable    ${resp_q.json()['data']['id']}
    ${opt2_id}=    Set Variable    ${resp_q.json()['data']['options'][1]['id']}

    ${o3}=    Create Dictionary    optionText=Torre    isCorrect=${FALSE}
    ${resp_o3}=    POST On Session    adm    /admin/licoes/${sid}/questoes/${q_id}/opcoes    json=${o3}
    Should Be Equal As Strings    ${resp_o3.status_code}    201
    ${opt3_id}=    Set Variable    ${resp_o3.json()['data']['id']}

    ${o3_upd}=    Create Dictionary    optionText=Torre editada
    ${resp_upd}=    PUT On Session    adm    /admin/licoes/${sid}/questoes/${q_id}/opcoes/${opt3_id}    json=${o3_upd}
    Should Be Equal As Strings    ${resp_upd.status_code}    200

    ${resp_del_o3}=    DELETE On Session    adm    /admin/licoes/${sid}/questoes/${q_id}/opcoes/${opt3_id}
    Should Be Equal As Strings    ${resp_del_o3.status_code}    200

    ${resp_min}=    DELETE On Session    adm    /admin/licoes/${sid}/questoes/${q_id}/opcoes/${opt2_id}    expected_status=any
    Should Be Equal As Strings    ${resp_min.status_code}    422

    ${resp_del_q}=    DELETE On Session    adm    /admin/licoes/${sid}/questoes/${q_id}
    Should Be Equal As Strings    ${resp_del_q.status_code}    200
