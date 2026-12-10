package android.graphics;
public class ColorMatrixColorFilter extends ColorFilter {
  public ColorMatrixColorFilter(ColorMatrix m) { matrix = m.getArray().clone(); }
  public ColorMatrixColorFilter(float[] a) {
    if (a.length < 20) throw new ArrayIndexOutOfBoundsException();
    matrix = new float[20];
    System.arraycopy(a, 0, matrix, 0, 20);
  }
  /** copies the filter's matrix into the given one */
  public void getColorMatrix(ColorMatrix colorMatrix) { if (colorMatrix != null) colorMatrix.set(matrix); }
}
