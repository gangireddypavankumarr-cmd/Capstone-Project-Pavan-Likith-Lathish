package com.farm.seedadviosory.ui.fieldsketch;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Custom view that renders a 4×4 grid of field cells.
 *
 * Each cell can be marked with one of four states:
 *   0 = Empty (white)
 *   1 = Good soil (green)
 *   2 = Waterlogged (blue)
 *   3 = Problem area / past disease (red)
 *   4 = Sandy / dry (orange)
 *
 * Tapping cycles through the states.
 * The grid state serialises to/from a 16-char string of digits.
 */
public class FieldSketchView extends View {

    public interface OnGridChangeListener {
        void onGridChanged(String gridState);
    }

    private static final int COLS   = 4;
    private static final int ROWS   = 4;
    private static final int CELLS  = COLS * ROWS;
    private static final int STATES = 5;
    private static final float GAP  = 4f;
    private static final float RADIUS = 8f;

    private final int[] grid = new int[CELLS];
    private final Paint fillPaint  = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint  = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint  = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float cellW, cellH;
    private OnGridChangeListener listener;

    // Colour palette per state
    private static final int[] FILL_COLORS = {
            0xFFE8F5E9,   // 0 empty      – very light green
            0xFF4CAF50,   // 1 good soil  – green
            0xFF42A5F5,   // 2 waterlogged – blue
            0xFFEF5350,   // 3 disease    – red
            0xFFFFB300,   // 4 sandy/dry  – amber
    };
    private static final String[] EMOJI = {"", "🌱", "💧", "⚠️", "☀️"};

    public FieldSketchView(Context context) { super(context); init(); }
    public FieldSketchView(Context context, AttributeSet attrs) { super(context, attrs); init(); }
    public FieldSketchView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle); init();
    }

    private void init() {
        gridPaint.setColor(Color.WHITE);
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(2f);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(28f);
    }

    public void setListener(OnGridChangeListener l) { listener = l; }

    // ----------------------------------------------------------------
    // Load / Save
    // ----------------------------------------------------------------

    /** Load a 16-char string of digits (e.g. "0000120034001200"). */
    public void loadState(String state) {
        if (state == null) return;
        for (int i = 0; i < CELLS && i < state.length(); i++) {
            char c = state.charAt(i);
            if (c >= '0' && c < ('0' + STATES)) grid[i] = c - '0';
        }
        invalidate();
    }

    /** Serialise current grid to a 16-char digit string. */
    public String saveState() {
        StringBuilder sb = new StringBuilder();
        for (int v : grid) sb.append(v);
        return sb.toString();
    }

    // ----------------------------------------------------------------
    // Drawing
    // ----------------------------------------------------------------

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        cellW = (w - GAP * (COLS + 1)) / COLS;
        cellH = (h - GAP * (ROWS + 1)) / ROWS;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xFFF5F7FA);

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int idx   = r * COLS + c;
                float left   = GAP + c * (cellW + GAP);
                float top    = GAP + r * (cellH + GAP);
                RectF rect = new RectF(left, top, left + cellW, top + cellH);

                fillPaint.setColor(FILL_COLORS[grid[idx]]);
                fillPaint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(rect, RADIUS, RADIUS, fillPaint);

                gridPaint.setColor(0xFFCCCCCC);
                canvas.drawRoundRect(rect, RADIUS, RADIUS, gridPaint);

                String em = EMOJI[grid[idx]];
                if (!em.isEmpty()) {
                    canvas.drawText(em, left + cellW / 2f,
                            top + cellH / 2f + textPaint.getTextSize() / 3f, textPaint);
                }
            }
        }
    }

    // ----------------------------------------------------------------
    // Touch
    // ----------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_DOWN) return true;
        int col = (int) ((event.getX() - GAP) / (cellW + GAP));
        int row = (int) ((event.getY() - GAP) / (cellH + GAP));
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS) return true;
        int idx = row * COLS + col;
        grid[idx] = (grid[idx] + 1) % STATES;
        invalidate();
        if (listener != null) listener.onGridChanged(saveState());
        return true;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int size = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(size, size); // square
    }
}
