package com.example.fungai.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.fungai.R;
import com.example.fungai.adapters.HistoryAdapter;
import com.example.fungai.models.ScanResult;
import com.google.gson.*;
import okhttp3.*;
import java.io.IOException;
import java.util.*;

public class HistoryActivity extends AppCompatActivity {

    private static final String API_URL = "http://localhost:5000";

    RecyclerView recyclerView;
    TextView tvTotalScans, tvTotalDetections, tvEmpty;
    ProgressBar progressBar;
    OkHttpClient client = new OkHttpClient();
    List<ScanResult> historyList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        recyclerView = findViewById(R.id.recyclerHistory);
        tvTotalScans = findViewById(R.id.tvTotalScans);
        tvTotalDetections = findViewById(R.id.tvTotalDetections);
        tvEmpty = findViewById(R.id.tvEmpty);
        progressBar = findViewById(R.id.progressBar);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        loadHistory();
    }

    private void loadHistory() {
        progressBar.setVisibility(View.VISIBLE);

        new Thread(() -> {
            try {
                Request request = new Request.Builder()
                        .url(API_URL + "/history")
                        .build();
                Response response = client.newCall(request).execute();
                String json = response.body().string();
                JsonArray arr = JsonParser.parseString(json).getAsJsonArray();

                historyList.clear();
                int totalDetections = 0;

                for (int i = arr.size() - 1; i >= 0; i--) {
                    JsonObject obj = arr.get(i).getAsJsonObject();
                    String id = obj.get("id").getAsString();
                    String date = obj.get("date").getAsString();
                    String image = obj.get("image").getAsString();

                    List<String> detections = new ArrayList<>();
                    List<Float> confidences = new ArrayList<>();

                    JsonArray detArr = obj.get("detections").getAsJsonArray();
                    JsonArray confArr = obj.get("confidences").getAsJsonArray();

                    for (int j = 0; j < detArr.size(); j++) {
                        detections.add(detArr.get(j).getAsString());
                        confidences.add(confArr.get(j).getAsFloat());
                    }

                    totalDetections += detections.size();
                    historyList.add(new ScanResult(
                            id, date, detections, confidences, image));
                }

                final int total = totalDetections;
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    tvTotalScans.setText(String.valueOf(historyList.size()));
                    tvTotalDetections.setText(String.valueOf(total));

                    if (historyList.isEmpty()) {
                        tvEmpty.setVisibility(View.VISIBLE);
                        recyclerView.setVisibility(View.GONE);
                    } else {
                        tvEmpty.setVisibility(View.GONE);
                        recyclerView.setVisibility(View.VISIBLE);
                        HistoryAdapter adapter = new HistoryAdapter(
                                historyList,
                                item -> Toast.makeText(this,
                                        item.getDetections().isEmpty() ?
                                                "Healthy plant!" :
                                                "Found: " + String.join(", ",
                                                        item.getDetections()),
                                        Toast.LENGTH_LONG).show()
                        );
                        recyclerView.setAdapter(adapter);
                    }
                });

            } catch (IOException e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    tvEmpty.setVisibility(View.VISIBLE);
                    tvEmpty.setText("Cannot connect to server.\nMake sure app.py is running.");
                });
            }
        }).start();
    }
}