package com.farm.seedadviosory.utils;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import com.farm.seedadviosory.data.model.RecommendationResponse;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates a shareable PDF of a recommendation result.
 * Simple text-based A4 layout with one section per variety,
 * with automatic pagination.
 */
public class RecommendationPdfGenerator {

    // A4 in PostScript points
    private static final int PAGE_WIDTH  = 595;
    private static final int PAGE_HEIGHT  = 842;
    private static final int MARGIN       = 40;
    private static final int LINE_GAP     = 6;

    private final Paint titlePaint  = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bodyPaint   = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint smallPaint  = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float y;
    private PdfDocument document;
    private PdfDocument.Page currentPage;

    public RecommendationPdfGenerator() {
        titlePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        titlePaint.setTextSize(18f);

        headerPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        headerPaint.setTextSize(12f);

        bodyPaint.setTypeface(Typeface.SANS_SERIF);
        bodyPaint.setTextSize(10f);

        smallPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC));
        smallPaint.setTextSize(8.5f);
    }

    /**
     * Backward-compatible overload — no translation.
     */
    public File generate(Context context, String crop, RecommendationResponse response) {
        return generate(context, crop, response, null);
    }

    /**
     * Build the PDF and return the written file, or null on failure.
     * @param translatedSummary optional translated advisory (null = use response.getSummary())
     */
    public File generate(Context context, String crop,
                          RecommendationResponse response,
                          String translatedSummary) {
        document = new PdfDocument();
        y = MARGIN;
        currentPage = newPage();

        // ---- Header ----
        drawText("FarmerAware — " + capitalize(crop) + " Seed Recommendation", titlePaint);
        drawText("Generated " + new java.text.SimpleDateFormat("dd MMM yyyy, HH:mm",
                java.util.Locale.getDefault()).format(new java.util.Date()), smallPaint);

        String location = "";
        String season = "";
        if (response != null && response.getRequest() != null) {
            location = nz(response.getRequest().getDistrict()) + ", " + nz(response.getRequest().getState());
            season = nz(response.getRequest().getSeason());
        }
        drawWrapped("Location: " + (location.isBlank() ? "—" : location)
                + "   Season: " + (season.isBlank() ? "—" : season), bodyPaint);

        // ---- AI advisory (use translated version if provided) ----
        String summaryText = (translatedSummary != null && !translatedSummary.isBlank())
                ? translatedSummary
                : (response != null ? response.getSummary() : null);
        if (summaryText != null && !summaryText.isBlank()) {
            y += LINE_GAP;
            drawText("Agronomic Advisory", headerPaint);
            drawWrapped(summaryText, bodyPaint);
        }

        // ---- Varieties ----
        if (response != null && response.getRecommendations() != null) {
            int i = 1;
            for (RecommendationResponse.RecommendationItem item : response.getRecommendations()) {
                y += LINE_GAP;
                drawText(i + ". " + nz(item.getVarietyName())
                                + (item.getSuitability() != null ? "   [" + item.getSuitability() + "]" : ""),
                        headerPaint);

                drawWrapped("Category: " + nz(item.getCategory())
                        + "  |  Season: " + nz(item.getSeason())
                        + "  |  Maturity: " + nz(item.getMaturityDays()), bodyPaint);
                drawWrapped("Yield: " + nz(item.getYieldRange())
                        + "  |  Irrigation: " + nz(item.getIrrigationCondition()), bodyPaint);

                if (item.getAdvantages() != null && !item.getAdvantages().isEmpty()) {
                    drawWrapped("Advantages: " + join(item.getAdvantages()), bodyPaint);
                }
                if (item.getMatchReasons() != null && !item.getMatchReasons().isEmpty()) {
                    drawWrapped("Why recommended: " + join(item.getMatchReasons()), bodyPaint);
                }
                if (item.getSourceOrganization() != null) {
                    drawWrapped("Source: " + item.getSourceOrganization()
                            + (item.getSourceDocument() != null ? " — " + item.getSourceDocument() : ""),
                            smallPaint);
                }
                i++;
            }
        }

        // ---- Footer ----
        y += LINE_GAP;
        drawWrapped("Generated by FarmerAware. Recommendations are based on documented "
                + "agricultural evidence; consult local agricultural experts before purchase.",
                smallPaint);

        document.finishPage(currentPage);

        // ---- Write file ----
        File dir = new File(context.getCacheDir(), "shared");
        if (!dir.exists() && !dir.mkdirs()) return null;

        File file = new File(dir, "FarmerAware_Recommendation.pdf");
        try (FileOutputStream out = new FileOutputStream(file)) {
            document.writeTo(out);
            return file;
        } catch (IOException e) {
            return null;
        } finally {
            document.close();
        }
    }

    // ----------------------------------------------------------------
    // Drawing helpers with automatic pagination
    // ----------------------------------------------------------------

    private PdfDocument.Page newPage() {
        PdfDocument.PageInfo info = new PdfDocument.PageInfo
                .Builder(PAGE_WIDTH, PAGE_HEIGHT, document.getPages().size() + 1).create();
        return document.startPage(info);
    }

    /** Draws one line, starting a new page when the bottom is reached. */
    private void drawText(String text, Paint paint) {
        if (y + paint.getTextSize() + LINE_GAP > PAGE_HEIGHT - MARGIN) {
            document.finishPage(currentPage);
            currentPage = newPage();
            y = MARGIN;
        }
        currentPage.getCanvas().drawText(text, MARGIN, y + paint.getTextSize(), paint);
        y += paint.getTextSize() + LINE_GAP;
    }

    /** Draws wrapped multi-line text. */
    private void drawWrapped(String text, Paint paint) {
        for (String line : wrap(text, paint, PAGE_WIDTH - 2 * MARGIN)) {
            drawText(line, paint);
        }
    }

    private List<String> wrap(String text, Paint paint, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) return lines;
        for (String paragraph : text.split("\n")) {
            String[] words = paragraph.split(" ");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                if (current.length() == 0) {
                    current.append(word);
                } else if (paint.measureText(current + " " + word) <= maxWidth) {
                    current.append(" ").append(word);
                } else {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                }
            }
            if (current.length() > 0) lines.add(current.toString());
        }
        return lines;
    }

    private String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append("; ");
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    private String nz(String s) {
        return s != null ? s : "—";
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase() + s.substring(1).toLowerCase();
    }
}
