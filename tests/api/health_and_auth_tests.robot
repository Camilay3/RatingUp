*** Settings ***
Resource    ../resources/keywords.robot

Suite Setup    Criar Sessao API    publica


*** Test Cases ***
Actuator health retorna status UP sem autenticacao
    ${resp}=    GET On Session    publica    /actuator/health
    Should Be Equal As Strings    ${resp.status_code}    200
    Should Be Equal As Strings    ${resp.json()['status']}    UP

Documentacao OpenAPI esta acessivel publicamente
    ${resp}=    GET On Session    publica    /v3/api-docs
    Should Be Equal As Strings    ${resp.status_code}    200
    Dictionary Should Contain Key    ${resp.json()}    openapi

Endpoint protegido de perfil rejeita acesso sem autenticacao
    Criar Sessao API    anon
    ${resp}=    GET On Session    anon    /conta/me    expected_status=any
    Should Be True    ${resp.status_code} in [401, 403]

Endpoint administrativo rejeita usuario comum com 403
    ${user}=    Cadastrar E Autenticar Usuario    comum_sec
    ${resp}=    GET On Session    comum_sec    /admin/contas/listar    expected_status=any
    Should Be Equal As Strings    ${resp.status_code}    403

Cadastro com dados invalidos retorna erro 400
    ${body}=    Create Dictionary
    ...    name=Curto
    ...    nickname=usr
    ...    email=email-invalido
    ...    telefone=123
    ...    password=fraca
    ${resp}=    POST On Session    publica    /conta/cadastro    json=${body}    expected_status=any
    Should Be Equal As Strings    ${resp.status_code}    400

Cadastro com email duplicado retorna erro
    ${user}=    Cadastrar Usuario Aleatorio    publica
    ${dup_suf}=    Generate Random String    6    [NUMBERS]
    ${body}=    Create Dictionary
    ...    name=Outro Usuario ${dup_suf}
    ...    nickname=dup${dup_suf}usr
    ...    email=${user['email']}
    ...    telefone=8598${dup_suf}
    ...    password=Robot@1234
    ${resp}=    POST On Session    publica    /conta/cadastro    json=${body}    expected_status=any
    Should Be True    ${resp.status_code} >= 400

Alteracao de senha com senha antiga incorreta retorna 422
    Cadastrar E Autenticar Usuario    pwd_err
    ${body}=    Create Dictionary    oldPassword=Errada@999    newPassword=Robot@5678
    ${resp}=    PUT On Session    pwd_err    /auth/change-password    json=${body}    expected_status=any
    Should Be Equal As Strings    ${resp.status_code}    422

Alteracao de senha com sucesso permite login com nova senha
    ${user}=    Cadastrar E Autenticar Usuario    pwd_ok    Robot@1234
    ${body}=    Create Dictionary    oldPassword=Robot@1234    newPassword=Robot@5678
    ${resp}=    PUT On Session    pwd_ok    /auth/change-password    json=${body}
    Should Be Equal As Strings    ${resp.status_code}    200
    Should Be Equal As Strings    ${resp.json()['status']}    True

    Criar Sessao API    pwd_relogin
    ${login_body}=    Create Dictionary    email=${user['email']}    password=Robot@5678
    ${resp_login}=    POST On Session    pwd_relogin    /auth/login    json=${login_body}
    Should Be Equal As Strings    ${resp_login.status_code}    200
