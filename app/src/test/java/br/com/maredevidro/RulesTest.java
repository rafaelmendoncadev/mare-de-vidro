package br.com.maredevidro;

import static br.com.maredevidro.Station.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class RulesTest {
    private static int passed;

    private RulesTest() {}

    public static void main(String[] args) {
        run("configuração, papéis e sorteio", RulesTest::roles);
        run("rotas, colisões e linha de visão", RulesTest::navigation);
        run("três painéis: erro, reinício e acerto", RulesTest::panels);
        run("manutenção individual, progresso único e vitória", RulesTest::maintenance);
        run("blecaute, cooldown, reparo e pressão crítica", RulesTest::sabotage);
        run("alcance do isolamento, testemunho, relato e expulsão", RulesTest::witness);
        run("chamada única, abstenção, empate e tempo de votação", RulesTest::council);
        run("paridade, observação e revanche", RulesTest::parity);
        run("160 partidas simuladas com bots e dois papéis", RulesTest::botRounds);
        System.out.println(passed + " grupos de testes passaram.");
    }

    private static void run(String label, Runnable rule) {
        rule.run();
        passed++;
        System.out.println("OK · " + label);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Match idle(Match.Choice choice) {
        Match match = new Match(6, choice, 41);
        for (Match.Agent bot : match.agents) bot.wait = 500;
        return match;
    }

    private static void roles() {
        boolean sawSpy = false;
        boolean sawTech = false;
        for (int bots = 4; bots <= 8; bots++) {
            for (int seed = 0; seed < 64; seed++) {
                for (Match.Choice choice : Match.Choice.values()) {
                    Match match = new Match(bots, choice, seed);
                    int spies = 0;
                    for (Match.Agent agent : match.agents) {
                        if (agent.spy) spies++;
                        require(walkable(agent.point.x, agent.point.y), "Spawn inválido");
                    }
                    require(spies == 1 && match.agents.length == bots + 1, "Elenco errado");
                    if (choice == Match.Choice.TECH) require(!match.human.spy, "Humano deve ser técnico");
                    if (choice == Match.Choice.SPY) require(match.human.spy, "Humano deve ser infiltrado");
                    if (choice == Match.Choice.ANY) {
                        sawSpy |= match.human.spy;
                        sawTech |= !match.human.spy;
                    }
                }
            }
        }
        require(sawSpy && sawTech, "Sorteio deve entregar os dois papéis");
    }

    private static void navigation() {
        List<Point> points = new ArrayList<>();
        Collections.addAll(points, NODES);
        Collections.addAll(points, CONSOLES);
        Collections.addAll(points, RADIO, LIGHTS, PRESSURE);
        for (Zone room : ROOMS) {
            points.add(new Point(room.left + 11, room.top + 11));
            points.add(new Point(room.right - 11, room.bottom - 11));
        }
        for (Zone link : LINKS) points.add(new Point((link.left + link.right) / 2, (link.top + link.bottom) / 2));
        for (Point point : points) {
            for (Point end : points) {
                Point last = point;
                for (Point segment : route(point, end)) {
                    require(line(last, segment, true), "Trecho passa pela parede");
                    last = segment;
                }
                require(last == end, "Caminho sem saída");
            }
        }
        require(route(NODES[0], new Point(487, 365)).isEmpty(), "Rota para o lado de fora");
        require(!line(NODES[0], NODES[4], false), "Linha de visão através da parede");
        Match match = idle(Match.Choice.TECH);
        match.human.point = new Point(251, 200);
        match.step(.05f, -1, 0);
        require(match.human.point.x == 251, "Movimento atravessou a parede");
        match.walkTo(NODES[5]);
        for (int i = 0; i < 300; i++) match.step(.05f, 0, 0);
        require(match.human.point == NODES[5], "Toque não concluiu a rota");
    }

    private static void panels() {
        Panel pulse = new Panel(Panel.Kind.PULSE, 0, Match.Sabotage.NONE, new Random(1));
        require(pulse.lit() == pulse.sequence[0], "Sinal inicial");
        pulse.pulse(pulse.sequence[0]);
        require(pulse.progress == 0, "Aceitou toque durante prévia");
        pulse.step(3.3f);
        pulse.pulse((pulse.sequence[0] + 1) % 4);
        require(pulse.preview() && pulse.progress == 0, "Falha não repetiu sequência");
        solve(pulse);
        Panel tune = new Panel(Panel.Kind.TUNE, 1, Match.Sabotage.NONE, new Random(2));
        tune.slider = 0;
        tune.confirm();
        require(!tune.success && !tune.feedback.isEmpty(), "Sintonia aceitou valor errado");
        solve(tune);
        Panel press = new Panel(Panel.Kind.PRESS, 2, Match.Sabotage.NONE, new Random(3));
        while (Math.abs(press.needle() - press.target) <= .12f) press.step(.04f);
        press.confirm();
        require(press.progress == 0 && !press.feedback.isEmpty(), "Válvula aceitou valor errado");
        solve(press);
    }

    private static void solve(Panel panel) {
        if (panel.kind == Panel.Kind.PULSE) {
            panel.step(3.3f);
            for (int key : panel.sequence) panel.pulse(key);
        } else if (panel.kind == Panel.Kind.TUNE) {
            panel.slider = panel.target;
            panel.confirm();
        } else {
            for (int i = 0; i < 2; i++) {
                int tries = 0;
                while (Math.abs(panel.needle() - panel.target) > .12f && tries++ < 200) panel.step(.04f);
                panel.confirm();
            }
        }
        require(panel.success, "O painel não é concluível");
    }

    private static void maintenance() {
        Match match = idle(Match.Choice.TECH);
        for (int i = 0; i < CONSOLES.length; i++) {
            match.human.point = CONSOLES[i];
            Panel panel = match.openPanel();
            require(panel != null && !match.accept(panel), "Painel incompleto validado");
            solve(panel);
            require(match.accept(panel), "Painel completo rejeitado");
            require(!match.accept(panel) && match.done == i + 1, "Progresso duplicado");
        }
        require(match.phase == Match.Phase.END && !match.spyWon && match.cause == Match.Cause.TASKS,
            "Manutenção não encerrou a partida");
    }

    private static void sabotage() {
        Match match = idle(Match.Choice.TECH);
        require(!match.startSabotage(match.human, Match.Sabotage.BLACKOUT), "Técnico sabotou a estação");
        match.sabotageCooldown = 0;
        require(match.startSabotage(match.infiltrator, Match.Sabotage.BLACKOUT), "Blecaute indisponível");
        require(!match.visible(new Point(271, 270), new Point(438, 270)), "Blecaute não altera visibilidade");
        require(!match.startSabotage(match.infiltrator, Match.Sabotage.PRESSURE), "Sabotagens sobrepostas");
        match.human.point = LIGHTS;
        Panel repair = match.openPanel();
        require(repair != null, "Conserto indisponível");
        solve(repair);
        require(match.accept(repair) && match.sabotage == Match.Sabotage.NONE, "O reparo não limpou a sabotagem");
        require(match.visible(new Point(271, 270), new Point(438, 270)), "Visão não restaurada");
        require(!match.startSabotage(match.infiltrator, Match.Sabotage.PRESSURE), "Cooldown ignorado");
        match.sabotageCooldown = 0;
        require(match.startSabotage(match.infiltrator, Match.Sabotage.PRESSURE), "Pressão indisponível");
        match.human.point = PRESSURE;
        Panel valve = match.openPanel();
        solve(valve);
        require(match.accept(valve) && match.sabotageLeft == 0, "Pressão não normalizou");
        match.sabotageCooldown = 0;
        require(match.startSabotage(match.infiltrator, Match.Sabotage.PRESSURE), "Pressão indisponível após reparo");
        for (int i = 0; i < 350; i++) match.step(.1f, 0, 0);
        require(match.phase == Match.Phase.END && match.spyWon && match.cause == Match.Cause.PRESSURE,
            "Colapso não deu a vitória ao infiltrado");
    }

    private static void witness() {
        Match match = idle(Match.Choice.TECH);
        Match.Agent spy = match.infiltrator;
        Match.Agent target = match.agents[spy.id == 1 ? 2 : 1];
        Match.Agent observer = match.agents[spy.id == 6 ? 5 : 6];
        for (Match.Agent agent : match.agents) agent.point = NODES[5];
        match.human.point = new Point(350, 270);
        observer.point = new Point(342, 278);
        spy.point = new Point(361, 270);
        require(!match.strike(spy, target), "Isolamento remoto");
        target.point = new Point(370, 270);
        require(!match.strike(spy, target), "Isolamento durante cooldown");
        match.strikeCooldown = 0;
        require(match.strike(spy, target), "Isolamento válido falhou");
        require(!target.active && observer.witnessed[spy.id] == target.id + 1, "Testemunha não memorizou o isolamento");
        require(!match.report(), "Relato imediato deveria falhar");
        match.councilCooldown = 0;
        for (int i = 0; i < 10; i++) match.step(.1f, 0, 0);
        require(match.report() && match.council.trace.agent == target, "Vestígio não foi relatado");
        require(match.council.statements.stream().anyMatch(line -> line.contains("Vi " + spy.name + " isolar")),
            "Depoimento direto ausente");
        require(match.flag(spy.id) && match.vote(spy.id), "Acusação ou voto inválido");
        require(match.council.removed == spy.id, "Testemunho não influenciou votos");
        match.leaveCouncil();
        require(match.phase == Match.Phase.END && !match.spyWon && match.cause == Match.Cause.VOTE,
            "Expulsão não deu a vitória à equipe técnica");
    }

    private static void council() {
        Match match = idle(Match.Choice.SPY);
        match.human.point = RADIO;
        require(!match.call(), "Chamada válida antes do cooldown");
        match.councilCooldown = 0;
        require(match.call(), "Chamada indisponível");
        require(!match.vote(0), "Voto em si deve falhar");
        match.agents[1].suspicion[2] = 8;
        match.agents[2].suspicion[1] = 8;
        match.agents[3].suspicion[1] = 8;
        match.agents[4].suspicion[2] = 8;
        match.agents[5].suspicion[3] = 8;
        require(match.vote(3), "Voto válido falhou");
        require(match.council.tie && match.council.removed == Match.SKIP, "Empate afastou um traje");
        match.leaveCouncil();
        match.human.point = RADIO;
        match.councilCooldown = 0;
        require(!match.call(), "Segunda chamada permitida");

        Match timeout = idle(Match.Choice.SPY);
        timeout.human.point = RADIO;
        timeout.councilCooldown = 0;
        timeout.call();
        timeout.councilLimit = .05f;
        timeout.step(.1f, 0, 0);
        require(timeout.phase == Match.Phase.TALLY && timeout.council.abstentions == timeout.activeCount(),
            "Tempo esgotado não registrou a abstenção");
    }

    private static void parity() {
        Match match = idle(Match.Choice.SPY);
        for (int i = 1; i < match.agents.length - 1; i++) {
            match.human.point = NODES[0];
            match.agents[i].point = new Point(363, 262);
            match.strikeCooldown = 0;
            require(match.strike(match.human, match.agents[i]), "Isolamento " + i);
        }
        require(match.activeCount() == 2 && match.phase == Match.Phase.END && match.spyWon
            && match.cause == Match.Cause.PARITY, "Paridade não encerrou o jogo");
        Match next = new Match(6, Match.Choice.SPY, 2);
        require(next.phase == Match.Phase.RUN && next.activeCount() == 7 && next.traces.isEmpty(), "Estado vazou para a revanche");

        Match observe = idle(Match.Choice.TECH);
        observe.infiltrator.point = observe.human.point;
        observe.strikeCooldown = 0;
        require(observe.strike(observe.infiltrator, observe.human), "Humano não entrou em observação");
        require(!observe.human.active && observe.action() == Match.Action.NONE && !observe.report(),
            "Observador pode interferir na rodada");
        observe.walkTo(NODES[5]);
        for (int i = 0; i < 300; i++) observe.step(.05f, 0, 0);
        require(observe.human.point == NODES[5], "Deslocamento em observação indisponível");
    }

    private static void botRounds() {
        int rounds = 160;
        int finished = 0;
        int sabotages = 0;
        int councils = 0;
        int work = 0;
        int repairs = 0;
        for (int seed = 0; seed < rounds; seed++) {
            Match.Choice choice = seed % 2 == 0 ? Match.Choice.TECH : Match.Choice.SPY;
            Match match = new Match(4 + seed % 5, choice, seed);
            for (int frame = 0; frame < 4_800 && match.phase != Match.Phase.END; frame++) {
                Match.Sabotage previous = match.sabotage;
                if (match.human.spy && match.sabotage == Match.Sabotage.NONE && match.sabotageCooldown == 0) {
                    match.startSabotage(match.human, Match.Sabotage.PRESSURE);
                }
                if (match.phase == Match.Phase.TALLY) match.leaveCouncil();
                else if (match.phase == Match.Phase.COUNCIL) {
                    councils++;
                    match.vote(Match.SKIP);
                }
                match.step(.05f, 0, 0);
                if (previous == Match.Sabotage.NONE && match.sabotage != previous) sabotages++;
                else if (previous != Match.Sabotage.NONE && match.sabotage == Match.Sabotage.NONE) repairs++;
                if (frame % 20 == 0) {
                    for (Match.Agent agent : match.agents) {
                        require(walkable(agent.point.x, agent.point.y), "Bot saiu da estação na semente " + seed);
                    }
                }
            }
            if (match.phase == Match.Phase.END) finished++;
            work += match.done;
        }
        require(finished == rounds, "Somente " + finished + " de " + rounds + " rodadas concluíram");
        require(councils > 10 && sabotages > 50 && work > 400 && repairs > 25,
            "Comportamento dos bots pouco variado: " + councils + "/" + sabotages + "/" + work + "/" + repairs);
        System.out.println("  " + finished + " encerradas, " + councils + " conselhos, " + sabotages
            + " sabotagens, " + repairs + " reparos e " + work + " painéis concluídos.");
    }
}
