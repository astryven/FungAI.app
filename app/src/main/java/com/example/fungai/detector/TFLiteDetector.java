package com.example.fungai.detector;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.util.Log;
import org.tensorflow.lite.Interpreter;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

public class TFLiteDetector {

    private final Interpreter interpreter;
    private static final int INPUT_SIZE = 640;
    private static final float CONF_THRESHOLD = 0.5f;
    private static final String[] CLASS_NAMES = {
            "Alternaria", "Fusarium", "Puccinia"
    };

    public static class Detection {
        public String className;
        public float confidence;
        public RectF box;

        public Detection(String className, float confidence, RectF box) {
            this.className = className;
            this.confidence = confidence;
            this.box = box;
        }
    }

    public TFLiteDetector(Context context) throws IOException {
        MappedByteBuffer model = loadModel(context, "best.tflite");
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(4);
        interpreter = new Interpreter(model, options);
    }

    private MappedByteBuffer loadModel(Context context, String fileName)
            throws IOException {
        AssetFileDescriptor fd = context.getAssets().openFd(fileName);
        FileInputStream fis = new FileInputStream(fd.getFileDescriptor());
        FileChannel channel = fis.getChannel();
        return channel.map(FileChannel.MapMode.READ_ONLY,
                fd.getStartOffset(), fd.getDeclaredLength());
    }

    public List<Detection> detect(Bitmap bitmap) {
        Bitmap resized = Bitmap.createScaledBitmap(
                bitmap, INPUT_SIZE, INPUT_SIZE, true);

        float[][][][] input = new float[1][INPUT_SIZE][INPUT_SIZE][3];
        for (int y = 0; y < INPUT_SIZE; y++) {
            for (int x = 0; x < INPUT_SIZE; x++) {
                int px = resized.getPixel(x, y);
                input[0][y][x][0] = ((px >> 16) & 0xFF) / 255.0f;
                input[0][y][x][1] = ((px >> 8) & 0xFF) / 255.0f;
                input[0][y][x][2] = (px & 0xFF) / 255.0f;
            }
        }

        int numDetections = 8400;
        float[][][] output = new float[1][7][numDetections];

        interpreter.run(input, output);

        // ✅ Debug — check output shape and values
        Log.d("TFLITE", "Output shape: [1]["
                + output[0].length + "]["
                + output[0][0].length + "]");

        // Log first 5 columns to see real values
        for (int i = 0; i < 5; i++) {
            Log.d("TFLITE", "Col " + i + ": "
                    + "x=" + output[0][0][i]
                    + " y=" + output[0][1][i]
                    + " w=" + output[0][2][i]
                    + " h=" + output[0][3][i]
                    + " c0=" + output[0][4][i]
                    + " c1=" + output[0][5][i]
                    + " c2=" + output[0][6][i]);
        }

        // Log columns with highest confidence
        for (int i = 0; i < numDetections; i++) {
            float maxConf = Math.max(output[0][4][i],
                    Math.max(output[0][5][i], output[0][6][i]));
            if (maxConf > 0.3f) {
                Log.d("TFLITE", "HIGH CONF Col " + i + ": "
                        + "x=" + output[0][0][i]
                        + " y=" + output[0][1][i]
                        + " w=" + output[0][2][i]
                        + " h=" + output[0][3][i]
                        + " c0=" + output[0][4][i]
                        + " c1=" + output[0][5][i]
                        + " c2=" + output[0][6][i]);
            }
        }

        return parseOutput(output[0], bitmap.getWidth(), bitmap.getHeight());
    }

    private List<Detection> parseOutput(float[][] output,
                                        int imgW, int imgH) {
        List<Detection> detections = new ArrayList<>();
        int numDetections = output[0].length;

        for (int i = 0; i < numDetections; i++) {
            float x = output[0][i];
            float y = output[1][i];
            float w = output[2][i];
            float h = output[3][i];

            float maxConf = 0;
            int classIdx = -1;
            for (int c = 0; c < CLASS_NAMES.length; c++) {
                float conf = output[4 + c][i];
                if (conf > maxConf) {
                    maxConf = conf;
                    classIdx = c;
                }
            }

            if (maxConf >= CONF_THRESHOLD && classIdx >= 0) {
                float x1 = (x - w / 2f) / INPUT_SIZE * imgW;
                float y1 = (y - h / 2f) / INPUT_SIZE * imgH;
                float x2 = (x + w / 2f) / INPUT_SIZE * imgW;
                float y2 = (y + h / 2f) / INPUT_SIZE * imgH;

                detections.add(new Detection(
                        CLASS_NAMES[classIdx],
                        maxConf * 100f,
                        new RectF(x1, y1, x2, y2)
                ));
            }
        }
        return detections;
    }

    public void close() {
        if (interpreter != null) interpreter.close();
    }
}