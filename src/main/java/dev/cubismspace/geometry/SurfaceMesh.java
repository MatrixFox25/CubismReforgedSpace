package dev.cubismspace.geometry;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns a {@link Patch} into flat polygons: the top of each column, a wall where the column beside it is lower, and the cut
 * where a column meets the next face. At the sides of the patch the walls go down to the bottom. So no gap shows to the patch
 * beside it, whatever its detail is, and the other patch hides what is too much. Two faces meet at the plane between them, where the height equals the distance from the
 * middle of the face. Each face keeps only what lies on its own side, as the blocks of the world do.
 */
public final class SurfaceMesh {
	/** Takes convex polygons with their corners counter-clockwise, seen from outside. */
	public interface Sink {
		/** The corners are x, y and z from the center of the planet, one after the other, and the normal is a unit vector. */
		void polygon(double[] corners, double normalX, double normalY, double normalZ, int color);
	}

	private static final double SQRT_HALF = Math.sqrt(0.5);

	private final Patch patch;
	private final int half;
	private final Sink sink;
	/** Under the lowest ground, where nothing shows. */
	private final double bottom;

	/**
	 * @param half   half the width of the planet
	 * @param lowest the height down to which the sides go: under all ground that can be beside this patch
	 */
	public static void build(Patch patch, int half, int lowest, Sink sink) {
		SurfaceMesh mesh = new SurfaceMesh(patch, half, Math.max(half + Math.min(lowest, patch.lowest()) - 1.0, 0.0), sink);
		for (int i = 0; i + 1 < patch.u().length; i++) {
			for (int j = 0; j + 1 < patch.v().length; j++) {
				mesh.column(i, j, patch.u()[i], patch.u()[i + 1], patch.v()[j], patch.v()[j + 1]);
			}
		}
	}

	/** A whole planet at once. */
	public static void build(Surface surface, Sink sink) {
		for (CubeFace face : CubeFace.values()) {
			build(surface.patch(face), surface.half(), surface.lowest(), sink);
		}
	}

	private SurfaceMesh(Patch patch, int half, double bottom, Sink sink) {
		this.patch = patch;
		this.half = half;
		this.bottom = bottom;
		this.sink = sink;
	}

	private void column(int i, int j, double u0, double u1, double v0, double v1) {
		CubeFace face = this.patch.face();
		double top = this.top(i, j);
		// The nearest corner to the middle of the face. A column with even that past the diagonal is part of another face.
		if (Math.max(nearest(u0, u1), nearest(v0, v1)) >= top) {
			return;
		}
		int color = this.patch.colors()[this.patch.index(i, j)];
		this.emit(face, color, 0, 1, 0, new double[][] {{u0, top, v0}, {u0, top, v1}, {u1, top, v1}, {u1, top, v0}});
		this.wall(face, color, top, i + 2 < this.patch.u().length ? this.top(i + 1, j) : this.bottom, 1, 0, u1, v0, v1);
		this.wall(face, color, top, i > 0 ? this.top(i - 1, j) : this.bottom, -1, 0, u0, v0, v1);
		this.wall(face, color, top, j + 2 < this.patch.v().length ? this.top(i, j + 1) : this.bottom, 0, 1, v1, u0, u1);
		this.wall(face, color, top, j > 0 ? this.top(i, j - 1) : this.bottom, 0, -1, v0, u0, u1);
		this.cut(face, color, top, 1, 0, u0, u1, v0, v1);
		this.cut(face, color, top, -1, 0, -u1, -u0, v0, v1);
		this.cut(face, color, top, 0, 1, v0, v1, u0, u1);
		this.cut(face, color, top, 0, -1, -v1, -v0, u0, u1);
	}

	/** The distance of the nearest point between two borders from the middle. */
	private static double nearest(double from, double to) {
		return from > 0.0 ? from : to < 0.0 ? -to : 0.0;
	}

	private double top(int i, int j) {
		return this.half + this.patch.heights()[this.patch.index(i, j)];
	}

	/** The side of a column toward (du, dv), at {@code at} on that axis and from {@code from} to {@code to} on the other one. */
	private void wall(CubeFace face, int color, double top, double low, int du, int dv, double at, double from, double to) {
		if (low < top) {
			this.emit(face, color, du, 0, dv, new double[][] {point(du, at, low, from), point(du, at, top, from), point(du, at, top, to), point(du, at, low, to)});
		}
	}

	/** The part of the plane to the face toward (du, dv) inside a column, which is from {@code near} to {@code far} that way. */
	private void cut(CubeFace face, int color, double top, int du, int dv, double near, double far, double from, double to) {
		double low = Math.max(near, this.bottom);
		double high = Math.min(far, top);
		if (low < high) {
			int sign = du + dv;
			this.emit(face, color, du * SQRT_HALF, -SQRT_HALF, dv * SQRT_HALF, new double[][] {
				point(du, sign * low, low, from), point(du, sign * high, high, from), point(du, sign * high, high, to), point(du, sign * low, low, to)});
		}
	}

	private static double[] point(int du, double at, double height, double along) {
		return du != 0 ? new double[] {at, height, along} : new double[] {along, height, at};
	}

	/** Keeps the part of a polygon that lies on the face, turns its outside outward and passes it on in the axes of the planet. */
	private void emit(CubeFace face, int color, double nu, double nh, double nv, double[][] corners) {
		List<double[]> points = List.of(corners);
		for (int axis = 0; axis <= 2; axis += 2) {
			points = onFace(onFace(points, axis, 1.0), axis, -1.0);
		}
		int count = points.size();
		if (count < 3) {
			return;
		}
		boolean turned = facing(points, nu, nh, nv) < 0.0;
		double[] out = new double[count * 3];
		for (int k = 0; k < count; k++) {
			double[] p = points.get(turned ? count - 1 - k : k);
			out[3 * k] = face.x(p[0], p[1], p[2]);
			out[3 * k + 1] = face.y(p[0], p[1], p[2]);
			out[3 * k + 2] = face.z(p[0], p[1], p[2]);
		}
		this.sink.polygon(out, face.x(nu, nh, nv), face.y(nu, nh, nv), face.z(nu, nh, nv), color);
	}

	/** The part of a polygon where the height is at least {@code sign} times the coordinate {@code axis}. */
	private static List<double[]> onFace(List<double[]> points, int axis, double sign) {
		int count = points.size();
		boolean whole = true;
		for (double[] p : points) {
			whole &= p[1] >= sign * p[axis];
		}
		if (whole) {
			return points;
		}
		List<double[]> kept = new ArrayList<>(count + 1);
		for (int k = 0; k < count; k++) {
			double[] from = points.get(k);
			double[] to = points.get((k + 1) % count);
			double inFrom = from[1] - sign * from[axis];
			double inTo = to[1] - sign * to[axis];
			if (inFrom >= 0.0) {
				kept.add(from);
			}
			if (inFrom > 0.0 && inTo < 0.0 || inFrom < 0.0 && inTo > 0.0) {
				double share = inFrom / (inFrom - inTo);
				kept.add(new double[] {from[0] + share * (to[0] - from[0]), from[1] + share * (to[1] - from[1]), from[2] + share * (to[2] - from[2])});
			}
		}
		return kept;
	}

	/** Positive when the corners run counter-clockwise, seen from where the normal points. */
	private static double facing(List<double[]> points, double nu, double nh, double nv) {
		double sum = 0.0;
		double[] first = points.get(0);
		for (int k = 1; k + 1 < points.size(); k++) {
			double[] a = points.get(k);
			double[] b = points.get(k + 1);
			double au = a[0] - first[0], ah = a[1] - first[1], av = a[2] - first[2];
			double bu = b[0] - first[0], bh = b[1] - first[1], bv = b[2] - first[2];
			sum += nu * (ah * bv - av * bh) + nh * (av * bu - au * bv) + nv * (au * bh - ah * bu);
		}
		return sum;
	}
}
