*** Settings ***
Resource    ../resources/keywords.robot

Suite Setup    Preparar Usuarios Para Testes De Conquistas


*** Keywords ***
Preparar Usuarios Para Testes De Conquistas
    ${user_a}=    Cadastrar E Autenticar Usuario    ach_a
    ${user_b}=    Cadastrar E Autenticar Usuario    ach_b
    Set Suite Variable    ${ACH_USER_A}    ${user_a}
    Set Suite Variable    ${ACH_USER_B}    ${user_b}


*** Test Cases ***
Listar catalogo completo de conquistas retorna todas as conquistas iniciais
    ${resp}=    GET On Session    ach_a    /achievement
    Should Be Equal As Strings    ${resp.status_code}    200
    ${catalogo}=    Set Variable    ${resp.json()}
    ${qtd}=    Get Length    ${catalogo}
    Should Be True    ${qtd} >= 13
    ${codes}=    Evaluate    [c['code'] for c in $catalogo]
    Should Contain    ${codes}    FIRST_LOGIN
    Should Contain    ${codes}    COMPLETE_10_LESSONS
    Should Contain    ${codes}    REACH_RATING_600
    Dictionary Should Contain Key    ${catalogo[0]}    type
    Dictionary Should Contain Key    ${catalogo[0]}    category
    Dictionary Should Contain Key    ${catalogo[0]}    targetValue
    Dictionary Should Contain Key    ${catalogo[0]}    rewardExperience

Filtrar catalogo de conquistas por categoria e tipo retorna apenas itens compativeis
    ${resp_cat}=    GET On Session    ach_a    /achievement    params=category=THEORETICAL
    Should Be Equal As Strings    ${resp_cat.status_code}    200
    ${cat_items}=    Set Variable    ${resp_cat.json()}
    Should Not Be Empty    ${cat_items}
    ${cats_validas}=    Evaluate    all(c['category'] == 'THEORETICAL' for c in $cat_items)
    Should Be True    ${cats_validas}

    ${resp_type}=    GET On Session    ach_a    /achievement    params=type=MILESTONE
    Should Be Equal As Strings    ${resp_type.status_code}    200
    ${type_items}=    Set Variable    ${resp_type.json()}
    Should Not Be Empty    ${type_items}
    ${types_validos}=    Evaluate    all(c['type'] == 'MILESTONE' for c in $type_items)
    Should Be True    ${types_validos}

    ${resp_comb}=    GET On Session    ach_a    /achievement    params=category=CONSISTENCY&type=ONE_SHOT
    Should Be Equal As Strings    ${resp_comb.status_code}    200
    ${comb_items}=    Set Variable    ${resp_comb.json()}
    Should Not Be Empty    ${comb_items}
    ${comb_validos}=    Evaluate    all(c['category'] == 'CONSISTENCY' and c['type'] == 'ONE_SHOT' for c in $comb_items)
    Should Be True    ${comb_validos}

Consultar conquista por codigo retorna 200 para existente e 404 para inexistente
    ${resp_ok}=    GET On Session    ach_a    /achievement/FIRST_LOGIN
    Should Be Equal As Strings    ${resp_ok.status_code}    200
    Should Be Equal As Strings    ${resp_ok.json()['code']}    FIRST_LOGIN
    Should Be Equal As Strings    ${resp_ok.json()['type']}    ONE_SHOT

    ${resp_404}=    GET On Session    ach_a    /achievement/CODIGO_INEXISTENTE    expected_status=any
    Should Be Equal As Strings    ${resp_404.status_code}    404
    Should Be Equal As Strings    ${resp_404.json()['code']}    ACHIEVEMENT_NOT_FOUND

Consultar conquistas do usuario autenticado retorna FIRST_LOGIN desbloqueada e respeita filtros
    ${resp_me}=    GET On Session    ach_a    /achievement/me
    Should Be Equal As Strings    ${resp_me.status_code}    200
    ${lista}=    Set Variable    ${resp_me.json()}
    ${login_item}=    Evaluate    next((a for a in $lista if a['code'] == 'FIRST_LOGIN'), None)
    Should Not Be Equal    ${login_item}    ${NONE}
    Dictionary Should Contain Key    ${login_item}    title
    Should Be Equal As Strings    ${login_item['isCompleted']}    True
    Should Be Equal As Integers    ${login_item['progressPercentage']}    100

    ${resp_filtered}=    GET On Session    ach_a    /achievement/me    params=onlyCompleted=true&category=CONSISTENCY
    Should Be Equal As Strings    ${resp_filtered.status_code}    200
    ${filtered}=    Set Variable    ${resp_filtered.json()}
    ${all_ok}=    Evaluate    all(a['isCompleted'] and a['category'] == 'CONSISTENCY' for a in $filtered)
    Should Be True    ${all_ok}

Concluir primeira licao desbloqueia FIRST_LESSON e incrementa COMPLETE_10_LESSONS automaticamente
    ${body}=    Create Dictionary    chapter=${1}    subtopic=${1}
    ${resp_prog}=    POST On Session    ach_a    /progresso/atualiza-fase    json=${body}
    Should Be Equal As Strings    ${resp_prog.status_code}    200

    ${resp_theo}=    GET On Session    ach_a    /achievement/me    params=category=THEORETICAL
    Should Be Equal As Strings    ${resp_theo.status_code}    200
    ${theo}=    Set Variable    ${resp_theo.json()}

    ${first_lesson}=    Evaluate    next((a for a in $theo if a['code'] == 'FIRST_LESSON'), None)
    Should Not Be Equal    ${first_lesson}    ${NONE}
    Should Be Equal As Strings    ${first_lesson['isCompleted']}    True

    ${ten_lessons}=    Evaluate    next((a for a in $theo if a['code'] == 'COMPLETE_10_LESSONS'), None)
    Should Not Be Equal    ${ten_lessons}    ${NONE}
    Should Be Equal As Integers    ${ten_lessons['currentProgress']}    1
    Should Be Equal As Integers    ${ten_lessons['progressPercentage']}    10
    Should Be Equal As Strings    ${ten_lessons['isCompleted']}    False

Consultar expositor de outro usuario retorna conquistas desbloqueadas e 404 para inexistente
    ${uid_a}=    Set Variable    ${ACH_USER_A['id']}
    ${resp_pub}=    GET On Session    ach_b    /achievement/users/${uid_a}
    Should Be Equal As Strings    ${resp_pub.status_code}    200
    ${pub_list}=    Set Variable    ${resp_pub.json()}
    Should Not Be Empty    ${pub_list}
    ${only_done}=    Evaluate    all(a['isCompleted'] for a in $pub_list)
    Should Be True    ${only_done}

    ${resp_all}=    GET On Session    ach_b    /achievement/users/${uid_a}    params=onlyCompleted=false&category=THEORETICAL
    Should Be Equal As Strings    ${resp_all.status_code}    200
    ${all_list}=    Set Variable    ${resp_all.json()}
    ${has_in_progress}=    Evaluate    any((not a['isCompleted']) and a['code'] == 'COMPLETE_10_LESSONS' for a in $all_list)
    Should Be True    ${has_in_progress}

    ${resp_404}=    GET On Session    ach_b    /achievement/users/999999    expected_status=any
    Should Be Equal As Strings    ${resp_404.status_code}    404
    Should Be Equal As Strings    ${resp_404.json()['code']}    USER_NOT_FOUND

Documentacao OpenAPI expoe endpoints de conquistas sob a tag Conquistas
    ${resp}=    GET On Session    ach_a    /v3/api-docs
    Should Be Equal As Strings    ${resp.status_code}    200
    ${doc}=    Set Variable    ${resp.json()}
    Dictionary Should Contain Key    ${doc['paths']}    /achievement
    Dictionary Should Contain Key    ${doc['paths']}    /achievement/{code}
    Dictionary Should Contain Key    ${doc['paths']}    /achievement/me
    Dictionary Should Contain Key    ${doc['paths']}    /achievement/users/{userId}
    ${tags}=    Evaluate    [t['name'] for t in $doc.get('tags', [])]
    Should Contain    ${tags}    Conquistas
