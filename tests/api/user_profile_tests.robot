*** Settings ***
Resource    ../resources/keywords.robot

Suite Setup    Preparar Usuario Para Testes De Perfil


*** Keywords ***
Preparar Usuario Para Testes De Perfil
    ${user}=    Cadastrar E Autenticar Usuario    perfil
    Set Suite Variable    ${PERFIL_USER}    ${user}


*** Test Cases ***
Consultar perfil autenticado retorna dados do usuario
    ${resp}=    GET On Session    perfil    /conta/me
    Should Be Equal As Strings    ${resp.status_code}    200
    Should Be Equal As Strings    ${resp.json()['status']}    True
    Should Be Equal As Strings    ${resp.json()['data']['email']}    ${PERFIL_USER['email']}
    Should Be Equal As Strings    ${resp.json()['data']['nickname']}    ${PERFIL_USER['nickname']}

Atualizar proprio perfil altera nome e telefone
    ${sufixo}=    Generate Random String    6    [NUMBERS]
    ${novo_nome}=    Set Variable    Robot Atualizado ${sufixo}
    ${novo_tel}=    Set Variable    8598${sufixo}
    ${body}=    Create Dictionary    name=${novo_nome}    telefone=${novo_tel}
    ${resp}=    PATCH On Session    perfil    /conta/me/atualizar    json=${body}
    Should Be Equal As Strings    ${resp.status_code}    200
    Should Be Equal As Strings    ${resp.json()['data']['name']}    ${novo_nome}
    Should Be Equal As Strings    ${resp.json()['data']['telefone']}    ${novo_tel}

Atualizar perfil com email invalido retorna 400
    ${body}=    Create Dictionary    email=formato-invalido
    ${resp}=    PATCH On Session    perfil    /conta/me/atualizar    json=${body}    expected_status=any
    Should Be Equal As Strings    ${resp.status_code}    400

Listar avatares disponiveis retorna lista valida
    ${resp}=    GET On Session    perfil    /avatar/avatar-list
    Should Be Equal As Strings    ${resp.status_code}    200
    Should Be Equal As Strings    ${resp.json()['status']}    True
    ${avatares}=    Set Variable    ${resp.json()['data']}
    Should Be True    isinstance($avatares, list)

Selecionar avatar disponivel atualiza imagem do usuario
    ${resp_list}=    GET On Session    perfil    /avatar/avatar-list
    Should Be Equal As Strings    ${resp_list.status_code}    200
    ${avatares}=    Set Variable    ${resp_list.json()['data']}
    ${qtd}=    Get Length    ${avatares}
    IF    ${qtd} > 0
        ${img}=    Set Variable    ${avatares[0]['imageName']}
        ${body}=    Create Dictionary    imageName=${img}
        ${resp}=    PATCH On Session    perfil    /avatar/update    json=${body}
        Should Be Equal As Strings    ${resp.status_code}    200
        Should Be Equal As Strings    ${resp.json()['status']}    True
    ELSE
        ${body}=    Create Dictionary    imageName=${EMPTY}
        ${resp}=    PATCH On Session    perfil    /avatar/update    json=${body}    expected_status=any
        Should Be Equal As Strings    ${resp.status_code}    400
    END

Consultar catalogo de conquistas retorna lista
    ${resp}=    GET On Session    perfil    /achievement
    Should Be Equal As Strings    ${resp.status_code}    200
    ${lista}=    Set Variable    ${resp.json()}
    Should Be True    isinstance($lista, list)

Consultar conquistas do usuario autenticado e por ID retorna 200
    ${resp_me}=    GET On Session    perfil    /achievement/me
    Should Be Equal As Strings    ${resp_me.status_code}    200
    ${uid}=    Set Variable    ${PERFIL_USER['id']}
    ${resp_user}=    GET On Session    perfil    /achievement/users/${uid}    params=onlyCompleted=false
    Should Be Equal As Strings    ${resp_user.status_code}    200
