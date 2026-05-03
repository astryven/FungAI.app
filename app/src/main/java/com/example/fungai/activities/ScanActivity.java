package com.example.fungai.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.example.fungai.R;
import com.example.fungai.detector.TFLiteDetector;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ScanActivity extends AppCompatActivity {

    ImageView ivPreview, ivResult;
    Button btnRunDetection;
    LinearLayout uploadZone, resultSection, detectionsContainer;
    ProgressBar progressBar;
    TextView tvError, tvDetectionCount;

    Uri selectedImageUri;
    TFLiteDetector detector;

    ActivityResultLauncher<String> pickImage = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    ivPreview.setImageURI(uri);
                    ivPreview.setVisibility(View.VISIBLE);
                    uploadZone.setVisibility(View.GONE);
                    resultSection.setVisibility(View.GONE);
                    tvError.setVisibility(View.GONE);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        ivPreview = findViewById(R.id.ivPreview);
        ivResult = findViewById(R.id.ivResult);
        btnRunDetection = findViewById(R.id.btnRunDetection);
        uploadZone = findViewById(R.id.uploadZone);
        resultSection = findViewById(R.id.resultSection);
        detectionsContainer = findViewById(R.id.detectionsContainer);
        progressBar = findViewById(R.id.progressBar);
        tvError = findViewById(R.id.tvError);
        tvDetectionCount = findViewById(R.id.tvDetectionCount);

        // Hide PDF button — not needed for offline mode
        View pdfBtn = findViewById(R.id.btnDownloadPdf);
        if (pdfBtn != null) pdfBtn.setVisibility(View.GONE);

        // Load model in background
        new Thread(() -> {
            try {
                detector = new TFLiteDetector(this);
                runOnUiThread(() ->
                        btnRunDetection.setEnabled(true));
            } catch (Exception e) {
                runOnUiThread(() ->
                        showError("Model load failed: " + e.getMessage()));
            }
        }).start();

        uploadZone.setOnClickListener(v -> pickImage.launch("image/*"));
        ivPreview.setOnClickListener(v -> pickImage.launch("image/*"));

        btnRunDetection.setEnabled(false);
        btnRunDetection.setText("Loading model...");

        btnRunDetection.setOnClickListener(v -> {
            if (selectedImageUri == null) {
                showError("Please select an image first");
                return;
            }
            if (detector == null) {
                showError("Model still loading, please wait...");
                return;
            }
            runDetection();
        });
    }

    private void runDetection() {
        progressBar.setVisibility(View.VISIBLE);
        btnRunDetection.setEnabled(false);
        btnRunDetection.setText("Analyzing...");
        tvError.setVisibility(View.GONE);
        resultSection.setVisibility(View.GONE);

        new Thread(() -> {
            try {
                // Load image
                InputStream is = getContentResolver()
                        .openInputStream(selectedImageUri);
                Bitmap original = BitmapFactory.decodeStream(is);

                // Run detection
                List<TFLiteDetector.Detection> detections =
                        detector.detect(original);

                // Draw bounding boxes
                Bitmap result = original.copy(
                        Bitmap.Config.ARGB_8888, true);
                Canvas canvas = new Canvas(result);

                Paint boxPaint = new Paint();
                boxPaint.setStrokeWidth(5f);
                boxPaint.setStyle(Paint.Style.STROKE);

                Paint textPaint = new Paint();
                textPaint.setTextSize(40f);
                textPaint.setStyle(Paint.Style.FILL);
                textPaint.setFakeBoldText(true);

                Paint bgPaint = new Paint();
                bgPaint.setStyle(Paint.Style.FILL);
                bgPaint.setColor(Color.argb(160, 0, 0, 0));

                List<String> names = new ArrayList<>();
                List<Float> confs = new ArrayList<>();

                for (TFLiteDetector.Detection d : detections) {
                    names.add(d.className);
                    confs.add(d.confidence);

                    int color;
                    switch (d.className) {
                        case "Puccinia":
                            color = Color.rgb(255, 215, 0);
                            break;
                        case "Fusarium":
                            color = Color.rgb(220, 50, 50);
                            break;
                        default:
                            color = Color.rgb(255, 140, 0);
                    }

                    boxPaint.setColor(color);
                    textPaint.setColor(color);

                    // Draw box
                    canvas.drawRect(d.box, boxPaint);

                    // Draw label background
                    String label = d.className + " "
                            + String.format("%.0f%%", d.confidence);
                    float textWidth = textPaint.measureText(label);
                    canvas.drawRect(
                            d.box.left, d.box.top - 50,
                            d.box.left + textWidth + 10,
                            d.box.top, bgPaint);

                    // Draw label
                    canvas.drawText(label,
                            d.box.left + 5,
                            d.box.top - 12, textPaint);
                }

                runOnUiThread(() ->
                        showResults(names, confs, result));

            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("Detection failed: " + e.getMessage());
                    progressBar.setVisibility(View.GONE);
                    btnRunDetection.setEnabled(true);
                    btnRunDetection.setText("Run Detection");
                });
            }
        }).start();
    }

    private void showResults(List<String> detections,
                             List<Float> confidences,
                             Bitmap resultBitmap) {
        progressBar.setVisibility(View.GONE);
        btnRunDetection.setEnabled(true);
        btnRunDetection.setText("Scan Again");
        resultSection.setVisibility(View.VISIBLE);
        ivResult.setImageBitmap(resultBitmap);
        tvDetectionCount.setText(
                detections.size() + " instance(s) detected");

        detectionsContainer.removeAllViews();

        if (detections.isEmpty()) {
            addHealthyCard();
            return;
        }

        // Get unique detections with max confidence
        Map<String, Float> uniqueMap = new LinkedHashMap<>();
        for (int i = 0; i < detections.size(); i++) {
            String name = detections.get(i);
            float conf = confidences.get(i);
            if (!uniqueMap.containsKey(name)
                    || uniqueMap.get(name) < conf) {
                uniqueMap.put(name, conf);
            }
        }

        for (Map.Entry<String, Float> entry : uniqueMap.entrySet()) {
            addDetectionCard(entry.getKey(), entry.getValue());
        }
    }

    private void addHealthyCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_badge_green);
        card.setPadding(32, 24, 32, 24);
        card.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, 16);
        card.setLayoutParams(p);

        TextView tv = new TextView(this);
        tv.setText("No fungi detected — plant looks healthy!");
        tv.setTextSize(13);
        tv.setTextColor(getResources().getColor(R.color.green_text));
        tv.setGravity(Gravity.CENTER);
        card.addView(tv);
        detectionsContainer.addView(card);
    }

    private void addDetectionCard(String name, float confidence) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(32, 24, 32, 24);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, 16);
        card.setLayoutParams(p);

        // Name + severity row
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvName = new TextView(this);
        tvName.setText(name);
        tvName.setTextSize(15);
        tvName.setTextColor(getResources().getColor(R.color.black));
        tvName.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tvName.setLayoutParams(np);

        boolean isHigh = !name.equals("Alternaria");
        TextView tvSev = new TextView(this);
        tvSev.setText(isHigh ? "High" : "Moderate");
        tvSev.setTextSize(10);
        tvSev.setPadding(16, 8, 16, 8);
        tvSev.setBackgroundResource(isHigh ?
                R.drawable.bg_badge_red : R.drawable.bg_badge_amber);
        tvSev.setTextColor(getResources().getColor(isHigh ?
                R.color.red_text : R.color.amber_text));

        row.addView(tvName);
        row.addView(tvSev);

        // Confidence bar
        LinearLayout confRow = new LinearLayout(this);
        confRow.setOrientation(LinearLayout.HORIZONTAL);
        confRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams crp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        crp.setMargins(0, 16, 0, 0);
        confRow.setLayoutParams(crp);

        ProgressBar bar = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(Math.round(confidence));
        bar.getProgressDrawable().setColorFilter(
                getResources().getColor(R.color.dark_green),
                android.graphics.PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams bp =
                new LinearLayout.LayoutParams(0, 20, 1f);
        bar.setLayoutParams(bp);

        TextView tvConf = new TextView(this);
        tvConf.setText(String.format("%.0f%%", confidence));
        tvConf.setTextSize(13);
        tvConf.setTextColor(getResources().getColor(R.color.dark_green));
        tvConf.setTypeface(null, android.graphics.Typeface.BOLD);
        tvConf.setPadding(16, 0, 0, 0);

        confRow.addView(bar);
        confRow.addView(tvConf);

        card.addView(row);
        card.addView(confRow);
        detectionsContainer.addView(card);
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (detector != null) detector.close();
    }
}