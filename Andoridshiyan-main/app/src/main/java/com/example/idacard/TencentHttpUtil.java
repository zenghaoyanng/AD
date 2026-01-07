package com.example.idacard;

import android.text.TextUtils;

import com.google.gson.Gson;
import com.example.idacard.BuildConfig;

import java.util.LinkedHashMap;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class TencentHttpUtil {

    private static final String SECRET_ID = BuildConfig.TENCENT_SECRET_ID;
    private static final String SECRET_KEY = BuildConfig.TENCENT_SECRET_KEY;

    private static final String HOST = "ocr.tencentcloudapi.com";
    private static final String SERVICE = "ocr";
    private static final String VERSION = "2018-11-19";
    private static final String ACTION = "IDCardOCR";
    private static final String REGION = "ap-guangzhou";
    private static final String ENDPOINT = "https://" + HOST;

    private static final MediaType JSON_MEDIA = MediaType.parse("application/json; charset=utf-8");
    private static final OkHttpClient client = new OkHttpClient();

    public interface SimpleCallBack {
        void onSuccess(String responseJson);
        void onFailure(Exception e);
    }

    public static void getIdCardDetails(String imageBase64, String cardSide, String config, SimpleCallBack callBack) {

        Runnable task = () -> {
            try {
                Map<String, Object> params = new LinkedHashMap<>();
                params.put("ImageBase64", imageBase64);

                if (!TextUtils.isEmpty(cardSide)) {
                    params.put("CardSide", cardSide);
                }

                if (!TextUtils.isEmpty(config)) {
                    params.put("Config", config);
                }

                String payload = new Gson().toJson(params);

                long timestamp = System.currentTimeMillis() / 1000;

                String authorization = TencentSignUtil.buildAuthorization(
                        SECRET_ID,
                        SECRET_KEY,
                        SERVICE,
                        HOST,
                        timestamp,
                        payload
                );

                RequestBody body = RequestBody.create(JSON_MEDIA, payload);

                Request.Builder builder = new Request.Builder();
                builder.url(ENDPOINT);
                builder.addHeader("Authorization", authorization);
                builder.addHeader("Host", HOST);
                builder.addHeader("Content-Type", "application/json; charset=utf-8");
                builder.addHeader("X-TC-Action", ACTION);
                builder.addHeader("X-TC-Version", VERSION);
                builder.addHeader("X-TC-Timestamp", String.valueOf(timestamp));
                builder.addHeader("X-TC-Region", REGION);
                builder.post(body);

                Request request = builder.build();

                try (Response response = client.newCall(request).execute()) {
                    String resp = response.body() != null ? response.body().string() : "";

                    if (!response.isSuccessful()) {
                        throw new RuntimeException("HTTP " + response.code() + "\n" + resp);
                    }

                    if (callBack != null) {
                        callBack.onSuccess(resp);
                    }
                }

            } catch (Exception ex) {
                if (callBack != null) {
                    callBack.onFailure(ex);
                }
            }
        };

        new Thread(task).start();
    }
}
