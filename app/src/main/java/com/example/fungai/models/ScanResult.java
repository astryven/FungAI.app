package com.example.fungai.models;

import java.util.List;

public class ScanResult {
    private String id;
    private String date;
    private List<String> detections;
    private List<Float> confidences;
    private String image;

    public ScanResult(String id, String date, List<String> detections,
                      List<Float> confidences, String image) {
        this.id = id;
        this.date = date;
        this.detections = detections;
        this.confidences = confidences;
        this.image = image;
    }

    public String getId() { return id; }
    public String getDate() { return date; }
    public List<String> getDetections() { return detections; }
    public List<Float> getConfidences() { return confidences; }
    public String getImage() { return image; }
}