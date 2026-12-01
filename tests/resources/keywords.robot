*** Settings ***
Library     RequestsLibrary
Library     Collections
Library     String
Resource    variables.robot


*** Keywords ***
Criar Sessao API
    [Arguments]    ${alias}
    Create Session    ${alias}    ${BASE_URL}    verify=False

Autenticar Como Admin
    [Arguments]    ${alias}=admin
    Criar Sessao API    ${alias}
    ${body}=    Create Dictionary    email=${ADMIN_EMAIL}    password=${ADMIN_PASS}
    ${resp}=    POST On Session    ${alias}    /auth/login    json=${body}
    Should Be Equal As Strings    ${resp.status_code}    200
    RETURN    ${resp}

Cadastrar Usuario Aleatorio
    [Arguments]    ${alias}=pub    ${password}=Robot@1234
    ${sufixo}=    Generate Random String    6    [NUMBERS]
    ${name}=    Set Variable    Usuario Robot ${sufixo}
    ${nickname}=    Set Variable    rob${sufixo}usr
    ${email}=    Set Variable    robot${sufixo}@ratingup.test
    ${telefone}=    Set Variable    8599${sufixo}
    ${body}=    Create Dictionary
    ...    name=${name}
    ...    nickname=${nickname}
    ...    email=${email}
    ...    telefone=${telefone}
    ...    password=${password}
    ${resp}=    POST On Session    ${alias}    /conta/cadastro    json=${body}
    Should Be Equal As Strings    ${resp.status_code}    201
    ${data}=    Set Variable    ${resp.json()['data']}
    ${user}=    Create Dictionary
    ...    id=${data['id']}
    ...    name=${name}
    ...    nickname=${nickname}
    ...    email=${email}
    ...    telefone=${telefone}
    ...    password=${password}
    RETURN    ${user}

Cadastrar E Autenticar Usuario
    [Arguments]    ${alias}    ${password}=Robot@1234
    Criar Sessao API    ${alias}
    ${user}=    Cadastrar Usuario Aleatorio    ${alias}    ${password}
    ${login_body}=    Create Dictionary    email=${user['email']}    password=${password}
    ${resp}=    POST On Session    ${alias}    /auth/login    json=${login_body}
    Should Be Equal As Strings    ${resp.status_code}    200
    RETURN    ${user}

Limpar Capitulo E Subtopico Temporarios
    [Arguments]    ${admin_alias}    ${chapter_id}    ${subtopic_id}=${NONE}
    IF    $subtopic_id is not None
        DELETE On Session    ${admin_alias}    /admin/subtopicos/${subtopic_id}    expected_status=any
    END
    IF    $chapter_id is not None
        DELETE On Session    ${admin_alias}    /admin/capitulos/${chapter_id}    expected_status=any
    END
