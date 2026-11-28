# Arquitetura

Aplicativo Android nativo, uma Activity em modo paisagem e Canvas com área lógica de 1280 × 720. O toque passa por alvos explícitos, controle direcional e navegação no mapa. Java, recursos Android e ferramentas oficiais do SDK, sem bibliotecas em tempo de execução. A Activity controla o ciclo de vida; a simulação recebe intervalos de tempo e entradas.

`Station` define a geometria, visibilidade e os caminhos. `Match` concentra regras, estados e comportamento dos agentes sem imports Android. `Panel` contém a lógica dos minijogos. `GameView` compõe as telas com `Art`. `GameAudio` sintetiza os sons em memória com PCM e os reproduz por `SoundPool`.

Cada partida é independente. As preferências (papel, bots e áudio) usam SharedPreferences. A política de jogo usa proximidade, visibilidade, temporizadores, memórias de testemunho e aleatoriedade sem acesso à rede.
