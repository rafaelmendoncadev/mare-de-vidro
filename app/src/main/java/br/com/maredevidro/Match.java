package br.com.maredevidro;

import static br.com.maredevidro.Station.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

final class Match {
    enum Choice {
        ANY("Sorteio"), TECH("Técnico"), SPY("Infiltrado");
        final String label;
        Choice(String label) { this.label = label; }
    }

    enum Sabotage {
        NONE("", ""), BLACKOUT("Blecaute", "Dínamo"), PRESSURE("Pressão crítica", "Bombas");
        final String label, location;
        Sabotage(String label, String location) {
            this.label = label;
            this.location = location;
        }
        Point console() {
            return this == PRESSURE ? Station.PRESSURE : Station.LIGHTS;
        }
    }

    enum Phase { RUN, COUNCIL, TALLY, END }
    enum Cause { TASKS, VOTE, PARITY, PRESSURE }
    enum Action { NONE, PANEL, REPAIR, RADIO }
    enum Intent { WORK, PATROL, REPAIR, HUNT, RETREAT }
    static final int SKIP = -1;
    static final int UNCAST = -2;
    static final float INTERACT = 38;
    static final float STRIKE = 32;
    static final float HUMAN_SPEED = 122;

    static final String[] NAMES = {"Você", "Nara", "Ivo", "Cora", "Bento", "Lia", "Rui", "Dora", "Caio"};
    static final int[] COLORS = {
        0xFF73F2CD, 0xFFFFAD79, 0xFF91BFFF, 0xFFF4CF6E, 0xFFF89CB9,
        0xFFB3DF90, 0xFFC2A8F4, 0xFF63D8EF, 0xFFF29B85
    };

    static final class Agent {
        final int id;
        final String name;
        final int color;
        final boolean spy;
        final float[] suspicion;
        final int[] witnessed;
        Point point;
        Point destination;
        ArrayDeque<Point> route = new ArrayDeque<>();
        Intent intent = Intent.PATROL;
        boolean active = true;
        int task = -1;
        int observed = -1;
        float working;
        float think;
        float wait;
        float gait;
        String lastSector = "Rádio";
        String observedSector = "Rádio";
        float observedAt = -100;

        Agent(int id, int count, boolean spy) {
            this.id = id;
            this.name = NAMES[id];
            this.color = COLORS[id];
            this.spy = spy;
            suspicion = new float[count];
            witnessed = new int[count];
        }
    }

    static final class Trace {
        final Agent agent;
        final Point point;
        final String sector;
        final float time;

        Trace(Agent agent, float time) {
            this.agent = agent;
            this.point = agent.point;
            this.sector = Station.sector(point);
            this.time = time;
        }
    }

    static final class Council {
        final Agent caller;
        final Trace trace;
        final List<String> statements = new ArrayList<>();
        final int[] votes;
        final int[] counts;
        int flagged = SKIP;
        int removed = SKIP;
        int abstentions;
        boolean tie;

        Council(Agent caller, Trace trace, int count) {
            this.caller = caller;
            this.trace = trace;
            votes = new int[count];
            Arrays.fill(votes, UNCAST);
            counts = new int[count];
        }
    }

    final Random random;
    final Agent[] agents;
    final Agent human;
    final Agent infiltrator;
    final boolean[] completed = new boolean[CONSOLES.length];
    final List<Trace> traces = new ArrayList<>();
    Phase phase = Phase.RUN;
    Cause cause;
    Sabotage sabotage = Sabotage.NONE;
    Council council;
    float elapsed;
    float councilLimit;
    float sabotageLeft;
    float strikeCooldown = 14;
    float sabotageCooldown = 13;
    float councilCooldown = 12;
    float inspectionCooldown;
    float noticeLeft;
    String notice = "";
    boolean called;
    boolean spyWon;
    int done;

    Match(int botCount, Choice choice, long seed) {
        if (botCount < 4 || botCount > 8) throw new IllegalArgumentException("Use quatro a oito bots");
        random = new Random(seed);
        agents = new Agent[botCount + 1];
        int spyId;
        if (choice == Choice.SPY) spyId = 0;
        else if (choice == Choice.TECH) spyId = 1 + random.nextInt(botCount);
        else spyId = random.nextInt(agents.length);
        for (int i = 0; i < agents.length; i++) agents[i] = new Agent(i, agents.length, i == spyId);
        human = agents[0];
        infiltrator = agents[spyId];
        if (human.spy) strikeCooldown = 9;
        regroup();
    }

    void regroup() {
        for (Agent agent : agents) {
            float angle = (float) (2 * Math.PI * agent.id / agents.length);
            agent.point = new Point(640 + 52 * (float) Math.sin(angle), 268 + 49 * (float) Math.cos(angle));
            agent.route.clear();
            agent.destination = null;
            agent.intent = Intent.PATROL;
            agent.lastSector = "Rádio";
            agent.wait = agent.id == 0 ? 0 : .7f + random.nextFloat() * 2;
            agent.think = 0;
            agent.working = 0;
            agent.task = -1;
            agent.gait = 0;
            agent.observed = -1;
            agent.observedAt = -100;
        }
    }

    void step(float seconds, float dx, float dy) {
        if (phase == Phase.COUNCIL) {
            councilLimit = Math.max(0, councilLimit - seconds);
            if (councilLimit == 0) vote(SKIP);
            return;
        }
        if (phase != Phase.RUN) return;
        elapsed += seconds;
        strikeCooldown = Math.max(0, strikeCooldown - seconds);
        sabotageCooldown = Math.max(0, sabotageCooldown - seconds);
        councilCooldown = Math.max(0, councilCooldown - seconds);
        inspectionCooldown = Math.max(0, inspectionCooldown - seconds);
        noticeLeft = Math.max(0, noticeLeft - seconds);
        if (sabotage == Sabotage.PRESSURE) {
            sabotageLeft = Math.max(0, sabotageLeft - seconds);
            if (sabotageLeft == 0) {
                end(true, Cause.PRESSURE);
                return;
            }
        }
        if (dx != 0 || dy != 0) {
            human.route.clear();
            human.destination = null;
            float norm = Math.max(1, (float) Math.hypot(dx, dy));
            float x = human.point.x + dx * HUMAN_SPEED * seconds / norm;
            float y = human.point.y + dy * HUMAN_SPEED * seconds / norm;
            if (walkable(x, human.point.y)) human.point = new Point(x, human.point.y);
            if (walkable(human.point.x, y)) human.point = new Point(human.point.x, y);
            human.gait += seconds * 14;
        } else advance(human, HUMAN_SPEED * seconds);
        for (int i = 1; i < agents.length && phase == Phase.RUN; i++) {
            Agent bot = agents[i];
            if (bot.active) updateBot(bot, seconds);
        }
    }

    void walkTo(Point point) {
        if (phase == Phase.RUN) aim(human, point);
    }

    private void aim(Agent agent, Point point) {
        agent.route = route(agent.point, point);
        agent.destination = agent.route.isEmpty() ? null : point;
    }

    private void advance(Agent agent, float speed) {
        while (speed > 0 && !agent.route.isEmpty()) {
            Point next = agent.route.peek();
            float distance = agent.point.distance(next);
            if (distance <= speed) {
                agent.point = next;
                agent.route.remove();
                speed -= distance;
            } else {
                float ratio = speed / distance;
                agent.point = new Point(agent.point.x + (next.x - agent.point.x) * ratio,
                    agent.point.y + (next.y - agent.point.y) * ratio);
                speed = 0;
            }
            agent.gait += .25f;
        }
        if (agent.route.isEmpty()) agent.destination = null;
    }

    private void updateBot(Agent bot, float seconds) {
        if (bot.wait > 0) {
            bot.wait -= seconds;
            return;
        }
        bot.think -= seconds;
        bot.lastSector = sector(bot.point);
        if (bot.think <= 0) {
            bot.think = .38f + random.nextFloat() * .25f;
            observe(bot);
            if (councilCooldown == 0) {
                Trace trace = nearTrace(bot, 46);
                if (trace != null && (!bot.spy || elapsed - trace.time > 13)) {
                    startCouncil(bot, trace);
                    return;
                }
            }
            if (bot.spy) decideSpy(bot);
            else decideTech(bot);
        }
        if (phase != Phase.RUN) return;
        advance(bot, (79 + bot.id % 4 * 5) * seconds);
        if (bot.intent == Intent.WORK && bot.task >= 0 && !completed[bot.task]
            && bot.point.distance(CONSOLES[bot.task]) < 13) {
            bot.working += seconds;
            if (bot.working > (human.spy ? 35 : 21) + bot.id % 4 * 3) {
                finishTask(bot.task);
                bot.task = -1;
                bot.wait = .8f;
            }
        } else if (bot.intent == Intent.REPAIR && sabotage != Sabotage.NONE
            && bot.point.distance(sabotage.console()) < 13) {
            bot.working += seconds;
            if (bot.working > (sabotage == Sabotage.PRESSURE ? 11 : 6) + bot.id % 4) {
                repair(sabotage);
                bot.wait = .7f;
            }
        } else if (bot.intent == Intent.WORK || bot.intent == Intent.REPAIR) {
            bot.working = 0;
        }
    }

    private void observe(Agent bot) {
        int nearby = -1;
        float best = 92;
        for (Agent other : agents) {
            if (!other.active || other == bot) continue;
            float distance = bot.point.distance(other.point);
            if (distance < best && visible(bot.point, other.point)) {
                best = distance;
                nearby = other.id;
            }
        }
        if (nearby >= 0) {
            bot.observed = nearby;
            bot.observedAt = elapsed;
            bot.observedSector = sector(agents[nearby].point);
        }
        for (Trace trace : traces) {
            if (!visible(bot.point, trace.point) || bot.point.distance(trace.point) > 120) continue;
            if (nearby >= 0 && agents[nearby].point.distance(trace.point) < 62) {
                bot.suspicion[nearby] = Math.max(bot.suspicion[nearby], 2.8f);
            }
            if (bot.point.distance(trace.point) > 28 && bot.intent != Intent.REPAIR
                && (!bot.spy || elapsed - trace.time > 13) && councilCooldown < 4) {
                aim(bot, trace.point);
                bot.intent = Intent.PATROL;
                break;
            }
        }
    }

    private void decideTech(Agent bot) {
        if (sabotage != Sabotage.NONE && repairer(bot)) {
            if (bot.intent != Intent.REPAIR || (bot.destination != null && bot.destination != sabotage.console())) {
                aim(bot, sabotage.console());
                bot.intent = Intent.REPAIR;
                bot.working = 0;
            }
            return;
        }
        if (bot.intent == Intent.PATROL && bot.destination != null) return;
        if (bot.task >= 0 && !completed[bot.task] && bot.intent == Intent.WORK) return;
        int best = -1;
        float cost = Float.POSITIVE_INFINITY;
        for (int i = 0; i < completed.length; i++) {
            if (completed[i]) continue;
            int assigned = 0;
            for (Agent other : agents) if (other.active && other != bot && other.task == i) assigned++;
            float preference = bot.point.distance(CONSOLES[i]) + assigned * 430 + random.nextInt(45);
            if (preference < cost) {
                cost = preference;
                best = i;
            }
        }
        if (best >= 0) {
            bot.intent = Intent.WORK;
            bot.task = best;
            bot.working = 0;
            aim(bot, CONSOLES[best]);
        }
    }

    private boolean repairer(Agent bot) {
        Point console = sabotage.console();
        float cost = bot.point.distance(console);
        if (bot.intent == Intent.REPAIR) cost -= 130;
        int closer = 0;
        for (Agent other : agents) {
            if (!other.active || other == bot || other.spy || other == human) continue;
            float theirs = other.point.distance(console);
            if (other.intent == Intent.REPAIR) theirs -= 130;
            if (theirs < cost || (theirs == cost && other.id < bot.id)) closer++;
        }
        return closer == 0;
    }

    private void decideSpy(Agent bot) {
        if (bot.intent == Intent.RETREAT && bot.destination != null) return;
        if (sabotage == Sabotage.NONE && sabotageCooldown == 0
            && (done >= 4 || random.nextFloat() < .12f)) {
            startSabotage(bot, done >= 4 || random.nextBoolean() ? Sabotage.PRESSURE : Sabotage.BLACKOUT);
        }
        Agent best = null;
        float cost = Float.POSITIVE_INFINITY;
        for (Agent target : agents) {
            if (target == bot || !target.active) continue;
            float distance = bot.point.distance(target.point);
            if (distance > 205 || !visible(bot.point, target.point)) continue;
            int watchers = witnesses(bot, target);
            boolean canStrike = strikeCooldown == 0 && distance <= STRIKE;
            boolean riskingWitness = canStrike && watchers == 1 && done >= 3 && random.nextFloat() < .20f;
            if (canStrike && (watchers == 0 || riskingWitness)) {
                strike(bot, target);
                patrol(bot, Intent.RETREAT);
                return;
            }
            float preference = distance + watchers * 98;
            if (preference < cost && watchers <= 1) {
                best = target;
                cost = preference;
            }
        }
        if (best != null && strikeCooldown < 4) {
            bot.intent = Intent.HUNT;
            aim(bot, best.point);
        } else if (bot.destination == null || bot.intent == Intent.HUNT) {
            patrol(bot, Intent.PATROL);
            bot.wait = random.nextFloat() * 2.4f;
        }
    }

    private void patrol(Agent bot, Intent intent) {
        bot.intent = intent;
        int next = random.nextInt(NODES.length);
        if (ROOMS[next].contains(bot.point.x, bot.point.y)) next = (next + 1) % NODES.length;
        aim(bot, CONSOLES[next]);
    }

    boolean visible(Point from, Point to) {
        float range = sabotage == Sabotage.BLACKOUT ? 119 : 232;
        return from.distance(to) <= range && line(from, to, false);
    }

    boolean near(Point point, Point target, float radius) {
        return point.distance(target) <= radius && line(point, target, false);
    }

    int nearbyStation() {
        for (int i = 0; i < CONSOLES.length; i++) {
            if ((human.spy || !completed[i]) && near(human.point, CONSOLES[i], INTERACT)) return i;
        }
        return -1;
    }

    Trace nearTrace(Agent agent, float distance) {
        for (Trace trace : traces) {
            if (elapsed - trace.time >= .8f && near(agent.point, trace.point, distance)) return trace;
        }
        return null;
    }

    Action action() {
        if (!human.active || phase != Phase.RUN) return Action.NONE;
        if (sabotage != Sabotage.NONE && near(human.point, sabotage.console(), INTERACT)) return Action.REPAIR;
        if (canCall()) return Action.RADIO;
        return nearbyStation() >= 0 ? Action.PANEL : Action.NONE;
    }

    void fakeInspection() {
        if (!human.spy || action() != Action.PANEL) return;
        if (inspectionCooldown > 0) {
            signal("A inspeção de fachada ainda está registrada.");
            return;
        }
        inspectionCooldown = 10;
        for (Agent observer : agents) {
            if (observer != human && observer.active && visible(observer.point, human.point)
                && observer.witnessed[human.id] == 0) {
                observer.suspicion[human.id] = Math.max(0, observer.suspicion[human.id] - .8f);
            }
        }
        signal("Você simulou uma inspeção em " + sector(human.point) + ".");
    }

    boolean canCall() {
        return !called && councilCooldown == 0 && sabotage == Sabotage.NONE && near(human.point, RADIO, INTERACT);
    }

    Panel openPanel() {
        if (action() == Action.REPAIR) {
            return new Panel(sabotage == Sabotage.PRESSURE ? Panel.Kind.PRESS : Panel.Kind.PULSE,
                -1, sabotage, random);
        }
        int index = nearbyStation();
        if (action() != Action.PANEL || index < 0 || human.spy) return null;
        return new Panel(Panel.Kind.values()[index % 3], index, Sabotage.NONE, random);
    }

    boolean accept(Panel panel) {
        if (!panel.success || !human.active || phase != Phase.RUN) return false;
        if (panel.repair != Sabotage.NONE && sabotage == panel.repair
            && near(human.point, sabotage.console(), INTERACT)) {
            repair(panel.repair);
            return true;
        }
        if (panel.station >= 0 && !human.spy && !completed[panel.station]
            && near(human.point, CONSOLES[panel.station], INTERACT)) {
            finishTask(panel.station);
            return true;
        }
        return false;
    }

    private void finishTask(int index) {
        completed[index] = true;
        done++;
        signal("Painel estabilizado · " + ROOMS[index].name);
        if (done == completed.length) end(false, Cause.TASKS);
    }

    boolean startSabotage(Agent agent, Sabotage kind) {
        if (phase != Phase.RUN || !agent.active || !agent.spy || kind == Sabotage.NONE
            || sabotage != Sabotage.NONE || sabotageCooldown > 0) return false;
        sabotage = kind;
        sabotageLeft = kind == Sabotage.PRESSURE ? 34 : 0;
        sabotageCooldown = kind == Sabotage.PRESSURE ? 38 : 30;
        signal(kind.label + " · reparo em " + kind.location);
        return true;
    }

    private void repair(Sabotage current) {
        sabotage = Sabotage.NONE;
        sabotageLeft = 0;
        for (Agent agent : agents) {
            if (agent.intent == Intent.REPAIR) {
                agent.intent = Intent.PATROL;
                agent.route.clear();
                agent.destination = null;
                agent.working = 0;
            }
        }
        signal(current == Sabotage.PRESSURE ? "Pressão normalizada" : "Iluminação restabelecida");
    }

    Agent strikeTarget() {
        if (!human.active || !human.spy || phase != Phase.RUN || strikeCooldown > 0) return null;
        Agent best = null;
        float distance = STRIKE;
        for (Agent agent : agents) {
            if (!agent.active || agent.spy) continue;
            float current = human.point.distance(agent.point);
            if (current <= distance && line(human.point, agent.point, false)) {
                distance = current;
                best = agent;
            }
        }
        return best;
    }

    int witnesses(Agent attacker, Agent target) {
        int count = 0;
        for (Agent observer : agents) {
            if (observer.active && observer != attacker && observer != target
                && visible(observer.point, attacker.point) && visible(observer.point, target.point)) count++;
        }
        return count;
    }

    boolean strike(Agent attacker, Agent target) {
        if (phase != Phase.RUN || target == null || !attacker.active || !attacker.spy || target.spy
            || !target.active || strikeCooldown > 0 || !near(attacker.point, target.point, STRIKE)) return false;
        for (Agent observer : agents) {
            if (observer.active && observer != attacker && observer != target
                && visible(observer.point, attacker.point) && visible(observer.point, target.point)) {
                observer.witnessed[attacker.id] = target.id + 1;
                observer.suspicion[attacker.id] += 13;
                if (observer == human) signal("Você viu " + attacker.name + " isolar " + target.name + "!");
            }
        }
        target.active = false;
        target.route.clear();
        traces.add(new Trace(target, elapsed));
        strikeCooldown = attacker == human ? 15 : 19;
        if (target == human) signal("Seu traje foi isolado. Você pode acompanhar a partida.");
        else if (attacker == human) signal(target.name + " foi isolado.");
        else if (human.witnessed[attacker.id] == target.id + 1) noticeLeft = 8;
        checkEnd();
        return true;
    }

    boolean report() {
        if (phase != Phase.RUN || !human.active || councilCooldown > 0) return false;
        Trace trace = nearTrace(human, 46);
        if (trace == null) return false;
        startCouncil(human, trace);
        return true;
    }

    boolean call() {
        if (phase != Phase.RUN || !human.active || !canCall()) return false;
        called = true;
        startCouncil(human, null);
        return true;
    }

    private void startCouncil(Agent caller, Trace trace) {
        phase = Phase.COUNCIL;
        councilLimit = human.active ? 42 : 9;
        council = new Council(caller, trace, agents.length);
        for (Agent bot : agents) {
            if (!bot.active || bot == human) continue;
            int best = suspect(bot, 7);
            boolean recent = bot.observed >= 0 && agents[bot.observed].active && elapsed - bot.observedAt <= 14;
            String observedName = recent ? (bot.observed == 0 ? "você" : agents[bot.observed].name) : "";
            if (best >= 0 && !bot.spy && bot.witnessed[best] > 0) {
                Agent target = agents[bot.witnessed[best] - 1];
                council.statements.add(bot.name + " · Vi " + agents[best].name + " isolar " + target.name + ".");
            } else if (bot.spy && trace != null) {
                if (recent && random.nextBoolean()) {
                    council.statements.add(bot.name + " · Cruzei com " + observedName + " em " + bot.observedSector + ".");
                } else {
                    council.statements.add(bot.name + " · Eu estava em " + bot.lastSector + ".");
                }
            } else if (trace != null && recent && bot.suspicion[bot.observed] >= 2.8f) {
                council.statements.add(bot.name + " · " + observedName + " estava perto do vestígio.");
            } else if (recent) {
                council.statements.add(bot.name + " · Vi " + observedName + " em " + bot.observedSector + ".");
            } else {
                council.statements.add(bot.name + " · Eu estava em " + bot.lastSector + ".");
            }
        }
    }

    boolean flag(int suspectId) {
        if (phase != Phase.COUNCIL || !human.active || suspectId <= 0 || suspectId >= agents.length
            || !agents[suspectId].active) return false;
        council.flagged = council.flagged == suspectId ? SKIP : suspectId;
        return true;
    }

    boolean vote(int suspectId) {
        if (phase != Phase.COUNCIL || suspectId < SKIP || suspectId >= agents.length
            || (suspectId >= 0 && (!human.active || suspectId == 0 || !agents[suspectId].active))) return false;
        if (human.active) council.votes[0] = suspectId;
        for (Agent bot : agents) {
            if (!bot.active || bot == human) continue;
            if (council.flagged >= 0 && council.flagged != bot.id) {
                int flagged = council.flagged;
                bot.suspicion[flagged] += human.witnessed[flagged] > 0 && !human.spy ? 8 : 1.25f;
            }
            for (Agent source : agents) {
                if (!source.active || source.spy || source == human || source == bot) continue;
                for (Agent accused : agents) {
                    if (source.witnessed[accused.id] > 0 && accused.active && accused != bot) {
                        bot.suspicion[accused.id] = Math.max(9, bot.suspicion[accused.id]);
                    }
                }
            }
            float threshold = council.trace == null ? 3.1f : 2.3f + random.nextFloat();
            int choice = suspect(bot, threshold);
            if (bot.spy && choice == SKIP && council.trace != null && random.nextFloat() < .64f) {
                choice = council.flagged > 0 && council.flagged != bot.id
                    ? council.flagged : randomActiveOther(bot.id);
            }
            council.votes[bot.id] = choice;
        }
        int[] ledger = council.counts;
        for (int cast : council.votes) {
            if (cast == SKIP) council.abstentions++;
            else if (cast >= 0) ledger[cast]++;
        }
        int most = council.abstentions;
        for (Agent agent : agents) {
            if (!agent.active || ledger[agent.id] == 0) continue;
            if (ledger[agent.id] > most) {
                most = ledger[agent.id];
                council.removed = agent.id;
                council.tie = false;
            } else if (ledger[agent.id] == most) {
                council.tie = true;
            }
        }
        if (council.tie) council.removed = SKIP;
        if (council.removed >= 0) agents[council.removed].active = false;
        phase = Phase.TALLY;
        return true;
    }

    private int suspect(Agent bot, float threshold) {
        int best = SKIP;
        float score = threshold;
        for (Agent other : agents) {
            if (!other.active || other == bot) continue;
            if (bot.suspicion[other.id] > score) {
                score = bot.suspicion[other.id];
                best = other.id;
            }
        }
        return best;
    }

    private int randomActiveOther(int except) {
        List<Integer> choices = new ArrayList<>();
        for (Agent agent : agents) if (agent.active && agent.id != except) choices.add(agent.id);
        return choices.get(random.nextInt(choices.size()));
    }

    void leaveCouncil() {
        if (phase != Phase.TALLY) return;
        phase = Phase.RUN;
        traces.clear();
        regroup();
        strikeCooldown = Math.max(strikeCooldown, 9);
        councilCooldown = 14;
        if (checkEnd()) return;
        for (Agent agent : agents) {
            for (int i = 0; i < agents.length; i++) {
                agent.suspicion[i] *= .6f;
                agent.witnessed[i] = 0;
            }
        }
        signal(human.active ? "Conselho encerrado." : "Você está fora do turno. Acompanhe a estação.");
    }

    int activeCount() {
        int count = 0;
        for (Agent agent : agents) if (agent.active) count++;
        return count;
    }

    private boolean checkEnd() {
        if (!infiltrator.active) end(false, Cause.VOTE);
        else if (activeCount() <= 2) end(true, Cause.PARITY);
        return phase == Phase.END;
    }

    private void end(boolean spyWon, Cause cause) {
        phase = Phase.END;
        this.spyWon = spyWon;
        this.cause = cause;
    }

    void signal(String message) {
        notice = message;
        noticeLeft = 4.5f;
    }
}
