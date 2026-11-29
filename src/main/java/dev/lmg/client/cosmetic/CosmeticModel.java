package dev.lmg.client.cosmetic;

import dev.lmg.client.LmgClient;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * A cosmetic loaded from JSON (built by tools/cosmetics/build.mjs, or imported from Blockbench).
 * Units are model pixels; y points down; the front of the player is -z.
 * Part transform: parent * translate(pivot + bob) * rotY * rotZ * rotX * scale (degrees).
 */
public final class CosmeticModel {
	public String id;
	public String name;
	public String category;
	public String description = "";
	public String anchor = "head";          // head | body | root
	public boolean tintable = true;
	public String defaultColor = "#FFFFFF";
	public boolean hideWithElytra;
	public String capeTexture;              // capes only: texture used by the vanilla cape layer
	public List<Part> parts = new ArrayList<>();

	/** Set for imported models whose textures were registered at runtime. */
	public transient Identifier customTexture;
	public transient boolean custom;

	public static final class Part {
		public String name;
		public int parent = -1;
		public float[] pivot = {0, 0, 0};
		public float[] rot = {0, 0, 0};
		public float scale = 1;
		public float[] crouchRot;
		public String render = "cutout";    // cutout | translucent | emissive
		public String texture;              // file in textures/cosmetic/, or null for plain white
		public String anchor;               // optional, top-level parts only: head | body | root | rightArm | leftArm | rightLeg | leftLeg
		transient String anchorUsed;        // what this part follows: its own anchor, its parent's, or the model's
		public List<Anim> anim = new ArrayList<>();
		public double[][] quads = new double[0][];

		// filled in by prepare()
		transient float[][] verts;          // per quad: 4 x (x, y, z, u, v)
		transient int[] top, bottom;
		transient boolean[] tint;
		transient float cx, cy, cz;         // centre, for outward normals
		transient float[] normals;          // per quad: nx, ny, nz (worked out once, pointing away from the centre)
		transient Identifier textureId;
		/** Quads still worth drawing on someone further away (indices into verts), or null for "all of them". */
		transient int[] lodMid, lodFar;
		/**
		 * Colours with a tint already applied, for the last few tints used (several players can wear the same
		 * cosmetic in different colours). Arrays are replaced, never changed in place, since queued geometry
		 * may still be holding the old ones.
		 */
		transient int[] tintKeys;            // set up in prepare()
		transient int[][] topTinted, bottomTinted;
		transient int tintNext;
	}

	/** Beyond these distances (blocks) bits smaller than about half a screen pixel are skipped. */
	static final double LOD_MID = 24, LOD_FAR = 48;
	/** Smallest quad (in model pixels squared, after part scaling) drawn at each distance. */
	private static final float MID_MIN_AREA = 0.1f, FAR_MIN_AREA = 0.5f;


	public static final class Anim {
		public String type;                 // wave | spin | bob | twitch
		public String axis = "y";
		public float amp, speed, phase, movingAmp, movingSpeed, offset, movingOffset, period = 1, duration;
	}

	/** Converts the raw JSON numbers into ready-to-draw arrays. Call once after loading. */
	public CosmeticModel prepare() {
		float[] partScale = new float[parts.size()];
		for (int pi = 0; pi < parts.size(); pi++) {
			Part p = parts.get(pi);
			partScale[pi] = (p.parent >= 0 && p.parent < pi ? partScale[p.parent] : 1f) * p.scale;
			// the centre (which way each quad's light faces) comes from every quad as written, copies included,
			// so dropping the copies below can't flip any face's shading
			double sx = 0, sy = 0, sz = 0;
			int count = 0;
			for (double[] q : p.quads) {
				if (q.length < 22) continue;
				for (int v = 0; v < 4; v++) {
					sx += q[v * 5];
					sy += q[v * 5 + 1];
					sz += q[v * 5 + 2];
					count++;
				}
			}
			p.quads = withoutDoubles(p.quads, !"cutout".equals(p.render));
			int n = p.quads.length;
			p.verts = new float[n][20];
			p.top = new int[n];
			p.bottom = new int[n];
			p.tint = new boolean[n];
			for (int i = 0; i < n; i++) {
				double[] q = p.quads[i];
				for (int k = 0; k < 20; k++) p.verts[i][k] = (float) q[k];
				p.top[i] = (int) (long) q[20];
				p.bottom[i] = (int) (long) q[21];
				p.tint[i] = q.length > 22 && q[22] != 0;
			}
			if (count > 0) {
				p.cx = (float) (sx / count);
				p.cy = (float) (sy / count);
				p.cz = (float) (sz / count);
			}
			p.normals = new float[n * 3];
			for (int i = 0; i < n; i++) CosmeticRenderer.normal(p.verts[i], p.cx, p.cy, p.cz, p.normals, i * 3);
			float s2 = partScale[pi] * partScale[pi];
			p.lodMid = bigEnough(p.verts, MID_MIN_AREA / s2);
			p.lodFar = bigEnough(p.verts, FAR_MIN_AREA / s2);
			p.tintKeys = new int[]{-1, -1, -1, -1};
			p.topTinted = new int[4][];
			p.bottomTinted = new int[4][];
			if (customTexture != null) p.textureId = customTexture;
			else p.textureId = LmgClient.id("textures/cosmetic/" + (p.texture == null ? "white.png" : p.texture));
			if (p.anim == null) p.anim = new ArrayList<>();
		}
		return this;
	}

	/**
	 * Drops a quad that's an exact copy of another one (same corners, colours and texture spots, in any order).
	 * Cosmetics are drawn from both sides anyway, so the back-to-back copies used to make thin things two-sided
	 * only doubled the work. For see-through parts two copies looked more solid than one, so the copy that stays
	 * gets the alpha the pair added up to: 1 - (1 - a)^n.
	 */
	static double[][] withoutDoubles(double[][] quads, boolean blended) {
		java.util.Map<String, Integer> seen = new java.util.HashMap<>();
		java.util.List<double[]> kept = new java.util.ArrayList<>(quads.length);
		java.util.List<Integer> layers = new java.util.ArrayList<>(quads.length);
		for (double[] q : quads) {
			if (q.length < 22) continue;
			String[] corners = new String[4];
			for (int v = 0; v < 4; v++) {
				long colour = (long) q[v < 2 ? 20 : 21];
				corners[v] = Math.round(q[v * 5] * 1000) + "," + Math.round(q[v * 5 + 1] * 1000) + "," + Math.round(q[v * 5 + 2] * 1000)
						+ "," + Math.round(q[v * 5 + 3] * 10000) + "," + Math.round(q[v * 5 + 4] * 10000) + "," + colour;
			}
			java.util.Arrays.sort(corners);
			String key = String.join("|", corners) + (q.length > 22 && q[22] != 0 ? "|t" : "");
			Integer at = seen.get(key);
			if (at != null) {
				layers.set(at, layers.get(at) + 1);
				continue;
			}
			seen.put(key, kept.size());
			kept.add(q);
			layers.add(1);
		}
		if (kept.size() == quads.length) return quads;
		double[][] out = new double[kept.size()][];
		for (int i = 0; i < out.length; i++) {
			double[] q = kept.get(i);
			int n = layers.get(i);
			if (blended && n > 1) {
				q = q.clone();
				q[20] = stackedAlpha((long) q[20], n);
				q[21] = stackedAlpha((long) q[21], n);
			}
			out[i] = q;
		}
		return out;
	}

	private static double stackedAlpha(long argb, int layers) {
		double a = ((argb >>> 24) & 255) / 255.0;
		long a2 = Math.round((1 - Math.pow(1 - a, layers)) * 255);
		return (double) ((Math.min(255, a2) << 24) | (argb & 0xFFFFFFL));
	}

	/** Indices of the quads at least this big, or null when that's all of them. */
	private static int[] bigEnough(float[][] verts, float minArea) {
		int[] keep = new int[verts.length];
		int n = 0;
		for (int i = 0; i < verts.length; i++) if (area(verts[i]) >= minArea) keep[n++] = i;
		return n == verts.length ? null : java.util.Arrays.copyOf(keep, n);
	}

	/** Area of a quad (as two triangles), in model pixels squared. */
	static float area(float[] v) {
		return tri(v, 0, 5, 10) + tri(v, 0, 10, 15);
	}

	private static float tri(float[] v, int a, int b, int c) {
		float ux = v[b] - v[a], uy = v[b + 1] - v[a + 1], uz = v[b + 2] - v[a + 2];
		float wx = v[c] - v[a], wy = v[c + 1] - v[a + 1], wz = v[c + 2] - v[a + 2];
		float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
		return 0.5f * (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
	}

	public int defaultRgb() {
		try {
			return Integer.parseInt(defaultColor.replace("#", ""), 16) & 0xFFFFFF;
		} catch (Exception e) {
			return 0xFFFFFF;
		}
	}
}
