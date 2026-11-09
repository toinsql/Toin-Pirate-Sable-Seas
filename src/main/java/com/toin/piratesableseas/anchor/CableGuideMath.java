package com.toin.piratesableseas.anchor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;

/** Local-space cable routing; guides consume existing cable rather than increasing its range. */
public final class CableGuideMath {
    public enum Face {
        DOWN(0, -1, 0), UP(0, 1, 0), NORTH(0, 0, -1), SOUTH(0, 0, 1), WEST(-1, 0, 0), EAST(1, 0, 0);
        public final int x, y, z;
        Face(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
        public Face opposite() { return values()[ordinal() ^ 1]; }
    }
    public record Cell(int x, int y, int z) {
        public Cell step(Face face) { return new Cell(x + face.x, y + face.y, z + face.z); }
        public Point center() { return new Point(x + 0.5, y + 0.5, z + 0.5); }
    }
    public record Point(double x, double y, double z) {}
    public record Ports(Face first, Face second) {
        public Face exit(Face entry) { return first == entry ? second : second == entry ? first : null; }
    }
    public record Route(List<Point> points, List<Cell> guides, Face exit, boolean valid) {
        public double length() {
            double result = 0.0;
            for (int i = 1; i < points.size(); i++) {
                Point a = points.get(i - 1), b = points.get(i);
                result += Math.sqrt(Math.pow(b.x - a.x, 2) + Math.pow(b.y - a.y, 2) + Math.pow(b.z - a.z, 2));
            }
            return result;
        }
        public Point outlet() { return points.getLast(); }
    }

    private CableGuideMath() {}

    public static boolean connects(Ports own, Face direction, Ports neighbor) {
        return neighbor != null && own.exit(direction) != null && neighbor.exit(direction.opposite()) != null;
    }

    public static Ports elbowPlacement(Face clickedFace, Face playerFacing, double hitHeight) {
        Face horizontal = clickedFace.y == 0 ? clickedFace.opposite() : playerFacing.opposite();
        Face vertical = clickedFace == Face.DOWN || clickedFace.y == 0 && hitHeight > 0.5 ? Face.UP : Face.DOWN;
        return new Ports(vertical, horizontal);
    }

    public static Route trace(Cell mount, double maxLength, Function<Cell, Ports> lookup) {
        List<Point> points = new ArrayList<>();
        List<Cell> guides = new ArrayList<>();
        var visited = new HashSet<Cell>();
        points.add(new Point(mount.x + 0.5, mount.y, mount.z + 0.5));
        Face travel = Face.DOWN;
        Cell next = mount.step(travel);
        boolean valid = true;
        while (true) {
            if (next.equals(mount)) { valid = false; break; }
            Ports ports = lookup.apply(next);
            if (ports == null) break;
            Face exit = ports.exit(travel.opposite());
            if (exit == null || !visited.add(next) || guides.size() + 2 > maxLength) {
                valid = false;
                break;
            }
            guides.add(next);
            Point center = next.center();
            points.add(center);
            points.add(new Point(center.x + exit.x * 0.5, center.y + exit.y * 0.5, center.z + exit.z * 0.5));
            travel = exit;
            next = next.step(exit);
        }
        return new Route(List.copyOf(points), List.copyOf(guides), travel, valid);
    }

    public static double minimumLength(double guidedLength) { return guidedLength + 1.0; }
    public static double freeLength(double totalLength, double guidedLength) { return Math.max(1.0, totalLength - guidedLength); }
}
