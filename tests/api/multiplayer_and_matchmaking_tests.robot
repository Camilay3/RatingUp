*** Settings ***
Resource    ../resources/keywords.robot

Suite Setup    Preparar Jogadores Multiplayer


*** Keywords ***
Preparar Jogadores Multiplayer
    ${a}=    Cadastrar E Autenticar Usuario    jogador_a
    ${b}=    Cadastrar E Autenticar Usuario    jogador_b
    Set Suite Variable    ${JOGADOR_A}    ${a}
    Set Suite Variable    ${JOGADOR_B}    ${b}


*** Test Cases ***
Criar partida aberta retorna 201 com status WAITING
    ${body}=    Create Dictionary    initialTimeSeconds=${300}    incrementSeconds=${2}
    ${resp}=    POST On Session    jogador_a    /games    json=${body}
    Should Be Equal As Strings    ${resp.status_code}    201
    ${data}=    Set Variable    ${resp.json()}
    Should Be Equal As Strings    ${data['gameStatus']}    WAITING
    Set Suite Variable    ${OPEN_GAME_ID}    ${data['gameId']}

Criar partida com controle de tempo invalido retorna 400
    ${body}=    Create Dictionary    initialTimeSeconds=${5}    incrementSeconds=${0}
    ${resp}=    POST On Session    jogador_b    /games    json=${body}    expected_status=any
    Should Be Equal As Strings    ${resp.status_code}    400

Listar partidas abertas exibe partida criada para outro jogador
    ${resp_open}=    GET On Session    jogador_b    /games/open
    Should Be Equal As Strings    ${resp_open.status_code}    200
    ${open_ids}=    Evaluate    [g['gameId'] for g in $resp_open.json()]
    List Should Contain Value    ${open_ids}    ${OPEN_GAME_ID}

    ${resp_mine}=    GET On Session    jogador_a    /games/mine
    Should Be Equal As Strings    ${resp_mine.status_code}    200
    ${mine_ids}=    Evaluate    [g['gameId'] for g in $resp_mine.json()]
    List Should Contain Value    ${mine_ids}    ${OPEN_GAME_ID}

Cancelar partida aberta pelo criador retorna 204
    ${resp}=    DELETE On Session    jogador_a    /games/${OPEN_GAME_ID}
    Should Be Equal As Strings    ${resp.status_code}    204

Consultar partida inexistente retorna 404
    ${resp}=    GET On Session    jogador_a    /games/999999    expected_status=any
    Should Be Equal As Strings    ${resp.status_code}    404

Entrar em partida aberta inicia jogo com status IN_PROGRESS
    ${body}=    Create Dictionary    initialTimeSeconds=${300}    incrementSeconds=${2}
    ${resp_create}=    POST On Session    jogador_a    /games    json=${body}
    Should Be Equal As Strings    ${resp_create.status_code}    201
    ${gid}=    Set Variable    ${resp_create.json()['gameId']}
    Set Suite Variable    ${ACTIVE_GAME_ID}    ${gid}

    ${resp_join}=    POST On Session    jogador_b    /games/${gid}/join
    Should Be Equal As Strings    ${resp_join.status_code}    200
    ${data}=    Set Variable    ${resp_join.json()}
    Should Be Equal As Strings    ${data['gameStatus']}    IN_PROGRESS

    IF    '${data["myColor"]}' == 'WHITE'
        Set Suite Variable    ${WHITE_SESSION}    jogador_b
        Set Suite Variable    ${BLACK_SESSION}    jogador_a
    ELSE
        Set Suite Variable    ${WHITE_SESSION}    jogador_a
        Set Suite Variable    ${BLACK_SESSION}    jogador_b
    END

Executar lance legal rejeitar lance fora de turno e listar historico de lances
    ${move_e4}=    Create Dictionary    from=e2    to=e4
    ${resp_ok}=    POST On Session    ${WHITE_SESSION}    /games/${ACTIVE_GAME_ID}/moves    json=${move_e4}
    Should Be Equal As Strings    ${resp_ok.status_code}    200
    Should Be Equal As Strings    ${resp_ok.json()['type']}    MOVE

    ${move_d4}=    Create Dictionary    from=d2    to=d4
    ${resp_turn}=    POST On Session    ${WHITE_SESSION}    /games/${ACTIVE_GAME_ID}/moves    json=${move_d4}    expected_status=any
    Should Be Equal As Strings    ${resp_turn.status_code}    422

    ${resp_moves}=    GET On Session    ${WHITE_SESSION}    /games/${ACTIVE_GAME_ID}/moves
    Should Be Equal As Strings    ${resp_moves.status_code}    200
    ${moves}=    Set Variable    ${resp_moves.json()}
    ${qtd}=    Get Length    ${moves}
    Should Be Equal As Integers    ${qtd}    1
    Should Be Equal As Strings    ${moves[0]['uci']}    e2e4

Abandonar partida encerra jogo por RESIGNATION e registra historico e ratings
    ${resp_resign}=    POST On Session    ${BLACK_SESSION}    /games/${ACTIVE_GAME_ID}/resign
    Should Be Equal As Strings    ${resp_resign.status_code}    200
    Should Be Equal As Strings    ${resp_resign.json()['gameStatus']}    FINISHED
    Should Be Equal As Strings    ${resp_resign.json()['endReason']}    RESIGNATION

    ${resp_ratings}=    GET On Session    ${WHITE_SESSION}    /games/ratings/me
    Should Be Equal As Strings    ${resp_ratings.status_code}    200

    ${resp_hist}=    GET On Session    ${WHITE_SESSION}    /games/history
    Should Be Equal As Strings    ${resp_hist.status_code}    200
    Should Be True    ${resp_hist.json()['totalElements']} >= 1

Consultar ranking multiplayer por categoria retorna pagina valida
    ${resp}=    GET On Session    jogador_a    /games/ranking    params=category=BLITZ
    Should Be Equal As Strings    ${resp.status_code}    200
    Dictionary Should Contain Key    ${resp.json()}    content

Entrar consultar status e sair da fila de matchmaking funciona
    ${join_body}=    Create Dictionary    initialTimeSeconds=${600}    incrementSeconds=${0}
    ${resp_join}=    POST On Session    jogador_a    /games/matchmaking/join    json=${join_body}
    Should Be Equal As Strings    ${resp_join.status_code}    200
    Should Be Equal As Strings    ${resp_join.json()['status']}    WAITING

    ${resp_status}=    GET On Session    jogador_a    /games/matchmaking/status
    Should Be Equal As Strings    ${resp_status.status_code}    200
    Should Be Equal As Strings    ${resp_status.json()['status']}    WAITING

    ${resp_leave}=    DELETE On Session    jogador_a    /games/matchmaking/leave
    Should Be Equal As Strings    ${resp_leave.status_code}    204

    ${resp_after}=    GET On Session    jogador_a    /games/matchmaking/status
    Should Be Equal As Strings    ${resp_after.status_code}    204

Matchmaking rejeita tempo invalido e emparelha dois jogadores automaticamente
    ${bad_body}=    Create Dictionary    initialTimeSeconds=${5}    incrementSeconds=${0}
    ${resp_bad}=    POST On Session    jogador_a    /games/matchmaking/join    json=${bad_body}    expected_status=any
    Should Be Equal As Strings    ${resp_bad.status_code}    400

    ${mm_body}=    Create Dictionary    initialTimeSeconds=${180}    incrementSeconds=${0}
    ${resp_a}=    POST On Session    jogador_a    /games/matchmaking/join    json=${mm_body}
    Should Be Equal As Strings    ${resp_a.status_code}    200
    Should Be Equal As Strings    ${resp_a.json()['status']}    WAITING

    ${resp_b}=    POST On Session    jogador_b    /games/matchmaking/join    json=${mm_body}
    Should Be Equal As Strings    ${resp_b.status_code}    200
    Should Be Equal As Strings    ${resp_b.json()['status']}    MATCHED
    ${matched_id}=    Set Variable    ${resp_b.json()['matchedGameId']}
    Should Not Be Equal    ${matched_id}    ${NONE}

    ${resp_end}=    POST On Session    jogador_b    /games/${matched_id}/resign
    Should Be Equal As Strings    ${resp_end.status_code}    200
