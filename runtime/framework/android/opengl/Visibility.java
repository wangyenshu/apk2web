// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/jni/android/opengl/util.cpp (the Visibility methods) and
// core/jni/android/opengl/poly_clip.cpp (Apache License 2.0; the clipper after Paul Heckbert's public domain one): in Java.
package android.opengl;

/**
 * A collection of utility methods for computing the visibility of triangle
 * meshes.
 *
 */
public class Visibility {
    public Visibility() {}

    private static final int POLY_CLIP_OUT = 0, POLY_CLIP_PARTIAL = 1, POLY_CLIP_IN = 2;
    private static final int POLY_NMAX = 10;

    /** an array argument's check (the JNI's ArrayHelper): its length past the offset */
    private static int check(Object array, int length, int offset, int minSize) {
        if (array == null) throw new IllegalArgumentException("array == null");
        if (offset < 0) throw new IllegalArgumentException("offset < 0");
        int remaining = length - offset;
        if (remaining < minSize) throw new IllegalArgumentException("length - offset < n");
        return remaining;
    }

    /**
     * Test whether a given triangle mesh is visible on the screen. The mesh
     * is specified as an indexed triangle list.
     *
     * @param ws the world space to screen space transform matrix, as an OpenGL
     * column matrix.
     * @param wsOffset an index into the ws array where the data starts.
     * @param positions the vertex positions (x, y, z).
     * @param positionsOffset the index in the positions array where the data
     *        starts.
     * @param indices the indices of the triangle list. The indices are
     * expressed as chars because they are unsigned 16-bit values.
     * @param indicesOffset the index in the indices array where the index data
     *        starts.
     * @param indexCount the number of indices in use. Typically a multiple of
     * three. If not a multiple of three, the remaining one or two indices will
     * be ignored.
     * @return -2 if all the vertices are offscreen
     * -1 if the vertices are not all offscreen
     * 0 if the vertices are all onscreen (the platform returns its clipper's outside (0), partial (1) or inside (2))
     * @throws IllegalArgumentException if ws is null, wsOffset < 0,
     * positions is null, positionsOffset < 0, indices is null,
     * indicesOffset < 0, indicesOffset > indices.length - indexCount
     */
    public static int visibilityTest(float[] ws, int wsOffset, float[] positions, int positionsOffset, char[] indices,
            int indicesOffset, int indexCount) {
        check(ws, ws == null ? 0 : ws.length, wsOffset, 16);
        int positionsLength = check(positions, positions == null ? 0 : positions.length, positionsOffset, 0);
        int indicesLength = check(indices, indices == null ? 0 : indices.length, indicesOffset, 0);
        if (indicesLength < indexCount) throw new IllegalArgumentException("length < offset + indexCount");
        if (indexCount < 3) return POLY_CLIP_OUT;
        // transform every vertex between the min and max indices, inclusive
        int minIndex = 65536, maxIndex = -1;
        for (int i = 0; i < indexCount; i++) {
            int index = indices[indicesOffset + i];
            if (index < minIndex) minIndex = index;
            if (index > maxIndex) maxIndex = index;
        }
        if (maxIndex * 3 + 3 > positionsLength) return -1;   // (the platform compares maxIndex * 3, reading past the end)
        int transformedIndexCount = maxIndex - minIndex + 1;
        float[] transformed = new float[transformedIndexCount * 4];
        for (int i = 0; i < transformedIndexCount; i++) {
            int src = positionsOffset + 3 * (minIndex + i);
            mx4transform(positions[src], positions[src + 1], positions[src + 2], 1.0f, ws, wsOffset, transformed, 4 * i);
        }
        // clip the triangles
        int result = POLY_CLIP_OUT;
        float[] poly = new float[POLY_NMAX * 4];
        int[] n = new int[1];
        for (int i = 0; i + 2 < indexCount; i += 3) {
            n[0] = 3;
            for (int v = 0; v < 3; v++) {
                System.arraycopy(transformed, 4 * (indices[indicesOffset + i + v] - minIndex), poly, 4 * v, 4);
            }
            result = clipToFrustum(poly, n);
            if (result != POLY_CLIP_OUT) return result;
        }
        return result;
    }

    /**
     * Given an OpenGL ES ModelView-Projection matrix (which implicitly
     * describes a frustum) and a list of spheres, determine which spheres
     * intersect the frustum.
     * <p>
     * A ModelView-Projection matrix can be computed by multiplying the
     * a Projection matrix by the a ModelView matrix (in that order.). There
     * are several possible ways to obtain the current ModelView and
     * Projection matrices. The most generally applicable way is to keep
     * track of the current matrices in application code. If that is not
     * convenient, there are two optional OpenGL ES extensions which may
     * be used to read the current matrices from OpenGL ES:
     * <ul>
     * <li>GL10Ext.glQueryMatrixxOES
     * <li>GL11.GL_MODELVIEW_MATRIX_FLOAT_AS_INT_BITS_OES and
     * GL_PROJECTION_MATRIX_FLOAT_AS_INT_BITS_OES
     * </ul>
     * The problem with reading back the matrices is that it will cause the
     * GPU to flush its commands, which can reduce performance.
     *
     * @param mvp a float array containing the mode-view-projection matrix
     * @param mvpOffset The offset of the mvp data within the mvp array.
     * @param spheres a float array containing the sphere data, in
     * (x, y, z, radius) quadruples
     * @param spheresOffset an offset into the spheres array where the sphere
     * data starts
     * @param spheresCount the number of spheres to cull
     * @param results an integer array containing the indices of the spheres
     * that are either contained entirely within or intersect the frustum.
     * @param resultsOffset an offset into the results array where the results
     * start
     * @param resultsCapacity the number of array elements available for storing
     * results
     * @return the number of spheres that intersected the frustum. Can be
     * larger than resultsCapacity, in which case only the first resultsCapacity
     * results are written into the results array.
     * @throws IllegalArgumentException if mvp is null, mvpOffset < 0,
     * mvpOffset > mvp.length - 16, spheres is null, spheresOffset < 0,
     * spheresOffset > spheres.length - sphereCount,
     * results is null, resultsOffset < 0, resultsOffset > results.length -
     * resultsCapacity.
     */
    public static int frustumCullSpheres(float[] mvp, int mvpOffset, float[] spheres, int spheresOffset, int spheresCount,
            int[] results, int resultsOffset, int resultsCapacity) {
        check(mvp, mvp == null ? 0 : mvp.length, mvpOffset, 16);
        check(spheres, spheres == null ? 0 : spheres.length, spheresOffset, spheresCount * 4);
        check(results, results == null ? 0 : results.length, resultsOffset, resultsCapacity);
        float[] frustum = new float[6 * 4];
        computeFrustum(mvp, mvpOffset, frustum);
        int outputCount = 0;
        for (int i = 0; i < spheresCount; i++) {
            if (sphereHitsFrustum(frustum, spheres, spheresOffset + 4 * i)) {
                if (outputCount < resultsCapacity) results[resultsOffset + outputCount] = i;
                outputCount++;
            }
        }
        return outputCount;
    }

    /**
     * Compute a bounding sphere for a set of points. It is approximately the
     * minimal bounding sphere of an axis-aligned box that bounds the points.
     *
     * @param positions positions in x, y, z triples
     * @param positionsOffset offset into positions array
     * @param positionsCount number of position triples to process
     * @param sphere array containing the output as (x, y, z, r)
     * @param sphereOffset offset where the sphere data will be written
     *
     * @throws IllegalArgumentException if positions is null,
     * positionsOffset < 0, positionsOffset > positions.length - positionsCount,
     * sphere is null, sphereOffset < 0, sphereOffset > sphere.length - 4.
     */
    public static void computeBoundingSphere(float[] positions, int positionsOffset, int positionsCount, float[] sphere,
            int sphereOffset) {
        check(positions, positions == null ? 0 : positions.length, positionsOffset, 0);
        check(sphere, sphere == null ? 0 : sphere.length, sphereOffset, 4);
        if (positionsCount < 1) throw new IllegalArgumentException("positionsCount < 1");
        int p = positionsOffset;
        // find bounding box
        float x0 = positions[p++], x1 = x0;
        float y0 = positions[p++], y1 = y0;
        float z0 = positions[p++], z1 = z0;
        for (int i = 1; i < positionsCount; i++) {
            float x = positions[p++];
            if (x < x0) x0 = x; else if (x > x1) x1 = x;
            float y = positions[p++];
            if (y < y0) y0 = y; else if (y > y1) y1 = y;
            float z = positions[p++];
            if (z < z0) z0 = z; else if (z > z1) z1 = z;
        }
        // the input meshes fit well into bounding boxes: the box's diagonal defines the sphere
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        sphere[sphereOffset] = x0 + dx * 0.5f;
        sphere[sphereOffset + 1] = y0 + dy * 0.5f;
        sphere[sphereOffset + 2] = z0 + dz * 0.5f;
        sphere[sphereOffset + 3] = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.5f;
    }

    // ------------------------------------------------------------------ util.cpp's helpers

    private static void mx4transform(float x, float y, float z, float w, float[] m, int mo, float[] dest, int d) {
        dest[d] = m[mo] * x + m[mo + 4] * y + m[mo + 8] * z + m[mo + 12] * w;
        dest[d + 1] = m[mo + 1] * x + m[mo + 5] * y + m[mo + 9] * z + m[mo + 13] * w;
        dest[d + 2] = m[mo + 2] * x + m[mo + 6] * y + m[mo + 10] * z + m[mo + 14] * w;
        dest[d + 3] = m[mo + 3] * x + m[mo + 7] * y + m[mo + 11] * z + m[mo + 15] * w;
    }

    private static void normalizePlane(float[] f, int p) {
        float rdist = 1.0f / (float) Math.sqrt(f[p] * f[p] + f[p + 1] * f[p + 1] + f[p + 2] * f[p + 2]);
        for (int i = 0; i < 4; i++) f[p + i] *= rdist;
    }

    /** whether the sphere intersects or is inside the frustum */
    private static boolean sphereHitsFrustum(float[] frustum, float[] s, int so) {
        float x = s[so], y = s[so + 1], z = s[so + 2], negRadius = -s[so + 3];
        for (int i = 0; i < 6; i++) {
            int p = 4 * i;
            float d = frustum[p] * x + frustum[p + 1] * y + frustum[p + 2] * z + frustum[p + 3];
            if (d <= negRadius) return false;
        }
        return true;
    }

    private static void computeFrustum(float[] m, int o, float[] f) {
        float m3 = m[o + 3], m7 = m[o + 7], m11 = m[o + 11], m15 = m[o + 15];
        int[] rows = {0, 0, 1, 1, 2, 2};
        float[] signs = {-1, 1, -1, 1, -1, 1};   // right, left, top, bottom, far, near
        for (int i = 0; i < 6; i++) {
            int r = rows[i];
            float s = signs[i];
            f[4 * i] = m3 + s * m[o + r];
            f[4 * i + 1] = m7 + s * m[o + 4 + r];
            f[4 * i + 2] = m11 + s * m[o + 8 + r];
            f[4 * i + 3] = m15 + s * m[o + 12 + r];
            normalizePlane(f, 4 * i);
        }
    }

    // ------------------------------------------------------------------ poly_clip.cpp: homogeneous convex polygon clipping

    /**
     * clips the convex polygon p against a plane, copying the part satisfying sign*s[index] < k*sw into q (vertices
     * are 4 floats: sx, sy, sz, sw)
     */
    private static int clipToHalfspace(float[] p, int pn, float[] q, int index, float sign, float k) {
        int qn = 0;
        int u = 4 * (pn - 1);
        float tu = sign * p[u + index] - p[u + 3] * k;
        for (int i = 0; i < pn; i++) {
            int v = 4 * i;
            float tv = sign * p[v + index] - p[v + 3] * k;
            if ((tu <= 0.0f) ^ (tv <= 0.0f)) {
                // the edge crosses the plane: add the intersection point
                float t = tu / (tu - tv);
                for (int c = 0; c < 4; c++) q[4 * qn + c] = p[u + c] + t * (p[v + c] - p[u + c]);
                qn++;
            }
            if (tv <= 0.0f) {
                // vertex v is in: copy it
                System.arraycopy(p, v, q, 4 * qn, 4);
                qn++;
            }
            u = v;
            tu = tv;
        }
        return qn;
    }

    /** clips the polygon (n[0] vertices in p1) to the frustum: inside, outside or partial (p1 then clipped) */
    private static int clipToFrustum(float[] p1, int[] n) {
        int x0out = 0, x1out = 0, y0out = 0, y1out = 0, z0out = 0, z1out = 0;
        for (int i = 0; i < n[0]; i++) {
            int v = 4 * i;
            float sw = p1[v + 3];
            if (p1[v] < -sw) x0out++;
            if (p1[v] > sw) x1out++;
            if (p1[v + 1] < -sw) y0out++;
            if (p1[v + 1] > sw) y1out++;
            if (p1[v + 2] < -sw) z0out++;
            if (p1[v + 2] > sw) z1out++;
        }
        if (x0out + x1out + y0out + y1out + z0out + z1out == 0) return POLY_CLIP_IN;
        int count = n[0];
        if (x0out == count || x1out == count || y0out == count || y1out == count || z0out == count || z1out == count) {
            n[0] = 0;
            return POLY_CLIP_OUT;
        }
        float[] p = p1, q = new float[POLY_NMAX * 4];
        int pn = count;
        int[] outs = {x0out, x1out, y0out, y1out, z0out, z1out};
        int[] index = {0, 0, 1, 1, 2, 2};
        float[] sign = {-1, 1, -1, 1, -1, 1};
        for (int plane = 0; plane < 6; plane++) {
            if (outs[plane] == 0) continue;
            int qn = clipToHalfspace(p, pn, q, index[plane], sign[plane], 1.0f);   // (the macro's k is sign * sign)
            if (qn == 0) {
                n[0] = 0;
                return POLY_CLIP_OUT;
            }
            float[] r = p;
            p = q;
            q = r;
            pn = qn;
        }
        if (p != p1) System.arraycopy(p, 0, p1, 0, 4 * pn);
        n[0] = pn;
        return POLY_CLIP_PARTIAL;
    }
}
