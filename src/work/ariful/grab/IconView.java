package work.ariful.grab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Small drawn icons, no font dependency. */
public class IconView extends View {
    public enum T { HOME, FOLDER, GEAR, DOWNLOAD, PASTE, SEARCH, PLAY, NOTE, DOC, CHECK, SHARE, TRASH }

    private final int color;
    private final int cutColor;
    private final T type;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    public IconView(Context c, T t, int color, int cutColor, int sizeDp) {
        super(c);
        this.type = t; this.color = color; this.cutColor = cutColor;
        fill.setColor(color); fill.setStyle(Paint.Style.FILL);
        stroke.setColor(color); stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND); stroke.setStrokeJoin(Paint.Join.ROUND);
        setWillNotDraw(false);
    }

    public void setColor(int c) { fill.setColor(c); stroke.setColor(c); invalidate(); }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float pad = w * 0.10f;
        float s = Math.min(w, h) - 2 * pad; // drawable square
        float x0 = (w - s) / 2, y0 = (h - s) / 2;
        float lw = Math.max(2f, s * 0.10f);
        stroke.setStrokeWidth(lw);
        fill.setColor(color); stroke.setColor(color);
        switch (type) {
            case HOME: {
                Path roof = new Path();
                roof.moveTo(x0 + s * 0.5f, y0 + s * 0.04f);
                roof.lineTo(x0, y0 + s * 0.46f);
                roof.lineTo(x0 + s, y0 + s * 0.46f);
                roof.close(); cv.drawPath(roof, fill);
                cv.drawRoundRect(x0 + s * 0.13f, y0 + s * 0.42f, x0 + s * 0.87f, y0 + s * 0.96f, s * 0.04f, s * 0.04f, fill);
                fill.setColor(cutColor);
                cv.drawRoundRect(x0 + s * 0.40f, y0 + s * 0.62f, x0 + s * 0.60f, y0 + s * 0.96f, s * 0.03f, s * 0.03f, fill);
                break;
            }
            case FOLDER: {
                cv.drawRoundRect(x0, y0 + s * 0.14f, x0 + s * 0.48f, y0 + s * 0.34f, s * 0.06f, s * 0.06f, fill);
                cv.drawRoundRect(x0, y0 + s * 0.24f, x0 + s, y0 + s * 0.94f, s * 0.08f, s * 0.08f, fill);
                break;
            }
            case GEAR: {
                float cx = x0 + s / 2, cy = y0 + s / 2;
                cv.drawCircle(cx, cy, s * 0.34f, stroke);
                cv.drawCircle(cx, cy, s * 0.14f, fill);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4.0;
                    float r1 = s * 0.44f, r2 = s * 0.52f;
                    cv.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                            cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, stroke);
                }
                break;
            }
            case DOWNLOAD: {
                cv.drawLine(x0 + s * 0.5f, y0 + s * 0.06f, x0 + s * 0.5f, y0 + s * 0.55f, stroke);
                Path tri = new Path();
                tri.moveTo(x0 + s * 0.30f, y0 + s * 0.42f);
                tri.lineTo(x0 + s * 0.70f, y0 + s * 0.42f);
                tri.lineTo(x0 + s * 0.5f, y0 + s * 0.68f);
                tri.close(); cv.drawPath(tri, fill);
                cv.drawLine(x0 + s * 0.12f, y0 + s * 0.88f, x0 + s * 0.88f, y0 + s * 0.88f, stroke);
                break;
            }
            case PASTE: {
                cv.drawRoundRect(x0 + s * 0.28f, y0 + s * 0.30f, x0 + s * 0.68f, y0 + s * 0.94f, s * 0.08f, s * 0.08f, stroke);
                cv.drawRoundRect(x0 + s * 0.42f, y0 + s * 0.04f, x0 + s * 0.82f, y0 + s * 0.68f, s * 0.08f, s * 0.08f, stroke);
                break;
            }
            case SEARCH: {
                cv.drawCircle(x0 + s * 0.42f, y0 + s * 0.42f, s * 0.28f, stroke);
                cv.drawLine(x0 + s * 0.63f, y0 + s * 0.63f, x0 + s * 0.92f, y0 + s * 0.92f, stroke);
                break;
            }
            case PLAY: {
                Path tri = new Path();
                tri.moveTo(x0 + s * 0.32f, y0 + s * 0.14f);
                tri.lineTo(x0 + s * 0.32f, y0 + s * 0.86f);
                tri.lineTo(x0 + s * 0.86f, y0 + s * 0.5f);
                tri.close(); cv.drawPath(tri, fill);
                break;
            }
            case NOTE: {
                cv.drawCircle(x0 + s * 0.32f, y0 + s * 0.76f, s * 0.14f, fill);
                cv.drawLine(x0 + s * 0.46f, y0 + s * 0.76f, x0 + s * 0.46f, y0 + s * 0.12f, stroke);
                cv.drawLine(x0 + s * 0.46f, y0 + s * 0.12f, x0 + s * 0.82f, y0 + s * 0.22f, stroke);
                break;
            }
            case DOC: {
                cv.drawRoundRect(x0 + s * 0.18f, y0 + s * 0.06f, x0 + s * 0.82f, y0 + s * 0.94f, s * 0.07f, s * 0.07f, stroke);
                cv.drawLine(x0 + s * 0.32f, y0 + s * 0.38f, x0 + s * 0.68f, y0 + s * 0.38f, stroke);
                cv.drawLine(x0 + s * 0.32f, y0 + s * 0.54f, x0 + s * 0.68f, y0 + s * 0.54f, stroke);
                cv.drawLine(x0 + s * 0.32f, y0 + s * 0.70f, x0 + s * 0.56f, y0 + s * 0.70f, stroke);
                break;
            }
            case CHECK: {
                Path p = new Path();
                p.moveTo(x0 + s * 0.14f, y0 + s * 0.55f);
                p.lineTo(x0 + s * 0.42f, y0 + s * 0.82f);
                p.lineTo(x0 + s * 0.88f, y0 + s * 0.22f);
                cv.drawPath(p, stroke);
                break;
            }
            case SHARE: {
                cv.drawCircle(x0 + s * 0.22f, y0 + s * 0.5f, s * 0.10f, stroke);
                cv.drawCircle(x0 + s * 0.78f, y0 + s * 0.20f, s * 0.10f, stroke);
                cv.drawCircle(x0 + s * 0.78f, y0 + s * 0.80f, s * 0.10f, stroke);
                cv.drawLine(x0 + s * 0.30f, y0 + s * 0.44f, x0 + s * 0.70f, y0 + s * 0.24f, stroke);
                cv.drawLine(x0 + s * 0.30f, y0 + s * 0.56f, x0 + s * 0.70f, y0 + s * 0.76f, stroke);
                break;
            }
            case TRASH: {
                cv.drawLine(x0 + s * 0.18f, y0 + s * 0.20f, x0 + s * 0.82f, y0 + s * 0.20f, stroke);
                cv.drawRoundRect(x0 + s * 0.26f, y0 + s * 0.30f, x0 + s * 0.74f, y0 + s * 0.94f, s * 0.06f, s * 0.06f, stroke);
                cv.drawLine(x0 + s * 0.42f, y0 + s * 0.42f, x0 + s * 0.42f, y0 + s * 0.80f, stroke);
                cv.drawLine(x0 + s * 0.58f, y0 + s * 0.42f, x0 + s * 0.58f, y0 + s * 0.80f, stroke);
                break;
            }
        }
    }
}
