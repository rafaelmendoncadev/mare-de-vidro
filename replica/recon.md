# Maré de Vidro · escopo funcional

Jogo Android de dedução social para uma pessoa, com simulação dos demais participantes no aparelho. A estação submarina, as regras específicas de observação, a interface e todos os elementos de produção são de criação própria.

| Fonte pública | Uso |
| --- | --- |
| [Innersloth · How to Play](https://www.innersloth.com/games/among-us/) | Referência de convenções do gênero: papéis secretos, objetivos coletivos, sabotagem, relatos e votação. |

| Tela | Entrada | Estados |
| --- | --- | --- |
| S01 · Configuração | Início ou voltar ao menu | Quantidade de bots, três preferências de papel, som |
| S02 · Briefing | Iniciar partida | Técnico ou Infiltrado |
| S03 · Estação | Briefing, painel, reunião e pausa | Exploração, infiltrado ativo, sabotagem em curso, observação |
| S04 · Painel | Ação contextual próxima de console | Pulso, sintonia, pressão, reparo, erro e conclusão |
| S05 · Conselho | Relato ou chamada no Rádio | Depoimentos, declaração, voto, abstenção, empate, expulsão |
| S06 · Resultado | Condição de vitória | Vitória ou derrota, revelar infiltrado, revanche e menu |
| S07 · Pausa | Pausa ou botão Voltar | Retomar, ajustar som ou voltar ao menu |

- F01 — Configurar, revelar papel, explorar, operar painéis e vencer por manutenção.
- F02 — Localizar vestígios ou chamar pelo Rádio, cruzar depoimentos, votar e retomar ou encerrar.
- F03 — Jogar como Infiltrado, semear suspeitas, isolar alvos, sabotar e alcançar uma condição de vitória.
- F04 — Observar quando afastado, chegar ao resultado e reiniciar a partida.
- Entidades da implementação: rodada, agente, sala, console, sabotagem, vestígio, evidência e votação. Tudo vive em memória, com preferências locais de configuração.
- Maiores esforços: navegação com colisão e linha de visão, comportamento contextual dos bots e interação por toque. Escopo de uma primeira versão com um mapa e um infiltrado. Multiplayer, contas e conteúdo do jogo de referência ficam fora do escopo.
