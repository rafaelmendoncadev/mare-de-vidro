package br.com.maredevidro;

import java.util.ArrayDeque;
import java.util.Arrays;

final class Station {
    static final float RADIUS = 10;
    static final class Point {
        final float x, y;

        Point(float x, float y) {
            this.x = x;
            this.y = y;
        }

        float distance(Point other) {
            return (float) Math.hypot(x - other.x, y - other.y);
        }
    }

    static final class Zone {
        final String name;
        final float left, top, right, bottom;

        Zone(String name, float left, float top, float right, float bottom) {
            this.name = name;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        boolean contains(float x, float y) {
            return x >= left && x <= right && y >= top && y <= bottom;
        }
    }

    static final Zone[] ROOMS = {
        new Zone("Viveiro", 240, 169, 472, 350),
        new Zone("Rádio", 530, 150, 750, 350),
        new Zone("Observatório", 808, 169, 1040, 350),
        new Zone("Oficina", 240, 408, 472, 592),
        new Zone("Bombas", 530, 408, 750, 612),
        new Zone("Dínamo", 808, 408, 1040, 592)
    };
    static final Zone[] LINKS = {
        new Zone("Passarela", 468, 232, 534, 292),
        new Zone("Passarela", 746, 232, 812, 292),
        new Zone("Passarela", 468, 473, 534, 533),
        new Zone("Passarela", 746, 473, 812, 533),
        new Zone("Passarela", 320, 346, 380, 412),
        new Zone("Passarela", 610, 346, 670, 412),
        new Zone("Passarela", 900, 346, 960, 412)
    };
    static final Point[] NODES = {
        new Point(350, 262), new Point(640, 262), new Point(930, 262),
        new Point(350, 503), new Point(640, 503), new Point(930, 503)
    };
    static final Point RADIO = new Point(641, 244);
    static final Point PRESSURE = new Point(700, 544);
    static final Point LIGHTS = new Point(994, 531);
    static final Point[] CONSOLES = {
        new Point(293, 282), new Point(582, 286), new Point(991, 283),
        new Point(292, 523), new Point(582, 527), new Point(871, 530)
    };

    static boolean floor(float x, float y) {
        for (Zone room : ROOMS) if (room.contains(x, y)) return true;
        for (Zone link : LINKS) if (link.contains(x, y)) return true;
        return false;
    }

    static boolean walkable(float x, float y) {
        return floor(x - RADIUS, y - RADIUS) && floor(x + RADIUS, y - RADIUS)
            && floor(x - RADIUS, y + RADIUS) && floor(x + RADIUS, y + RADIUS);
    }

    static boolean line(Point from, Point to, boolean clearance) {
        int steps = Math.max(1, (int) Math.ceil(from.distance(to) / 6));
        for (int i = 0; i <= steps; i++) {
            float x = from.x + (to.x - from.x) * i / steps;
            float y = from.y + (to.y - from.y) * i / steps;
            if (!(clearance ? walkable(x, y) : floor(x, y))) return false;
        }
        return true;
    }

    static String sector(Point point) {
        for (Zone room : ROOMS) if (room.contains(point.x, point.y)) return room.name;
        return "Passarela";
    }

    static ArrayDeque<Point> route(Point from, Point to) {
        ArrayDeque<Point> path = new ArrayDeque<>();
        if (!walkable(to.x, to.y)) return path;
        if (line(from, to, true)) {
            path.add(to);
            return path;
        }
        Point[] points = Arrays.copyOf(NODES, NODES.length + 2);
        int source = NODES.length;
        int target = source + 1;
        points[source] = from;
        points[target] = to;
        float[] distance = new float[points.length];
        int[] previous = new int[points.length];
        boolean[] visited = new boolean[points.length];
        Arrays.fill(distance, Float.POSITIVE_INFINITY);
        Arrays.fill(previous, -1);
        distance[source] = 0;
        for (int i = 0; i < points.length; i++) {
            int current = -1;
            for (int j = 0; j < points.length; j++) {
                if (!visited[j] && (current < 0 || distance[j] < distance[current])) current = j;
            }
            if (!Float.isFinite(distance[current]) || current == target) break;
            visited[current] = true;
            for (int j = 0; j < points.length; j++) {
                float next = distance[current] + points[current].distance(points[j]);
                if (!visited[j] && next < distance[j] && line(points[current], points[j], true)) {
                    distance[j] = next;
                    previous[j] = current;
                }
            }
        }
        if (previous[target] < 0) return path;
        for (int i = target; i != source; i = previous[i]) path.addFirst(points[i]);
        return path;
    }
}
