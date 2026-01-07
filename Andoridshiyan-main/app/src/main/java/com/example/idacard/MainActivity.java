package com.example.idacard;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.File;

/**
 * 页面主要负责：拍照、展示图片、组装 OCR 参数并提交给工具类，同时处理返回值。
 * 大部分逻辑依然写在 Activity 中，更利于实验课理解。
 */
public class MainActivity extends AppCompatActivity {

    private static final int REQ_CAMERA_PERMISSION = 1001;
    private static final int MSG_OCR_SUCCESS = 1;
    private static final int MSG_OCR_FAIL = 2;

    private Button btnScan;
    private ImageView ivPhoto;
    private TextView tvResult;
    private RadioGroup rgSide;
    private CheckBox cbCropIdCard;
    private CheckBox cbCropPortrait;
    private ProgressBar pbLoading;

    private File photoFile;
    private Uri photoUri;

    private ActivityResultLauncher<Intent> cameraLauncher;

    private Handler ocrHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        initHandler();
        initCameraLauncher();
        initButton();
    }

    /** 绑定控件 */
    private void initViews() {
        btnScan = findViewById(R.id.btn_scan);
        ivPhoto = findViewById(R.id.iv_photo);
        tvResult = findViewById(R.id.tv_result);
        rgSide = findViewById(R.id.rg_side);
        cbCropIdCard = findViewById(R.id.cb_crop_idcard);
        cbCropPortrait = findViewById(R.id.cb_crop_portrait);
        pbLoading = findViewById(R.id.pb_loading);
    }

    /** 主线程 Handler：后台 OCR 结果回到 UI */
    private void initHandler() {
        ocrHandler = new Handler(Looper.getMainLooper()) {
            @Override
            public void handleMessage(@NonNull Message msg) {
                pbLoading.setVisibility(View.GONE);

                if (msg.what == MSG_OCR_SUCCESS) {
                    tvResult.setText(parseOcrResult((String) msg.obj));
                } else if (msg.what == MSG_OCR_FAIL) {
                    tvResult.setText((String) msg.obj);
                }
            }
        };
    }

    /** 注册新版相机回调 */
    private void initCameraLauncher() {
        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {

                    if (result.getResultCode() == RESULT_OK) {

                        Bitmap bitmap = ImageUtil.decodeSampledBitmapFromFile(
                                photoFile.getAbsolutePath(),
                                1280,
                                1280
                        );

                        if (bitmap == null) {
                            Toast.makeText(this, "图片加载失败", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        ivPhoto.setImageBitmap(bitmap);

                        String base64 = ImageUtil.bitmapToBase64(bitmap);

                        if (TextUtils.isEmpty(base64)) {
                            Toast.makeText(this, "Base64 生成失败", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        startOcr(base64);
                    }
                }
        );
    }

    /** 拍照按钮逻辑（检查权限 → 打开相机） */
    private void initButton() {
        btnScan.setOnClickListener(v -> {

            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {

                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.CAMERA},
                        REQ_CAMERA_PERMISSION
                );

            } else {
                openCamera();
            }
        });
    }

    /** 打开系统相机 */
    private void openCamera() {
        try {
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);

            if (intent.resolveActivity(getPackageManager()) == null) {
                Toast.makeText(this, "没有可用相机应用", Toast.LENGTH_SHORT).show();
                return;
            }

            photoFile = createImageFile();

            photoUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    photoFile
            );

            intent.putExtra(MediaStore.EXTRA_OUTPUT, photoUri);
            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION |
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);

            cameraLauncher.launch(intent);

        } catch (Exception e) {
            Toast.makeText(this, "相机打开失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** 创建保存图片的文件 */
    private File createImageFile() {
        File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);

        if (dir != null && !dir.exists()) {
            dir.mkdirs();
        }

        return new File(dir, "idcard_" + System.currentTimeMillis() + ".jpg");
    }

    /** 发起 OCR 请求 */
    private void startOcr(String imageBase64) {
        pbLoading.setVisibility(View.VISIBLE);
        tvResult.setText("识别中…");

        String cardSide = null;

        int checkedId = rgSide.getCheckedRadioButtonId();
        if (checkedId == R.id.rb_front) {
            cardSide = "FRONT";
        } else if (checkedId == R.id.rb_back) {
            cardSide = "BACK";
        }

        String configString = null;
        try {
            JSONObject cfg = new JSONObject();

            if (cbCropIdCard.isChecked()) cfg.put("CropIdCard", true);
            if (cbCropPortrait.isChecked()) cfg.put("CropPortrait", true);

            if (cfg.length() > 0) configString = cfg.toString();

        } catch (Exception ignore) {}

        TencentHttpUtil.getIdCardDetails(
                imageBase64,
                cardSide,
                configString,
                new TencentHttpUtil.SimpleCallBack() {
                    @Override
                    public void onSuccess(String json) {
                        Message msg = Message.obtain();
                        msg.what = MSG_OCR_SUCCESS;
                        msg.obj = json;
                        ocrHandler.sendMessage(msg);
                    }

                    @Override
                    public void onFailure(Exception e) {
                        Message msg = Message.obtain();
                        msg.what = MSG_OCR_FAIL;
                        msg.obj = "请求失败：\n" + e.getMessage();
                        ocrHandler.sendMessage(msg);
                    }
                }
        );
    }

    /** 从腾讯云 JSON 中提取身份证字段 */
    private String parseOcrResult(String json) {
        try {
            JSONObject root = new JSONObject(json);
            JSONObject resp = root.optJSONObject("Response");

            if (resp == null) return "返回格式异常：\n" + json;

            if (resp.has("Error")) {
                JSONObject err = resp.optJSONObject("Error");
                return "接口报错：\nCode=" + err.optString("Code")
                        + "\nMessage=" + err.optString("Message")
                        + "\nRequestId=" + resp.optString("RequestId");
            }

            StringBuilder sb = new StringBuilder("【身份证识别结果】\n");

            appendIfNotEmpty(sb, "姓名：", resp.optString("Name"));
            appendIfNotEmpty(sb, "性别：", resp.optString("Sex"));
            appendIfNotEmpty(sb, "民族：", resp.optString("Nation"));
            appendIfNotEmpty(sb, "出生：", resp.optString("Birth"));
            appendIfNotEmpty(sb, "住址：", resp.optString("Address"));
            appendIfNotEmpty(sb, "身份证号：", resp.optString("IdNum"));

            appendIfNotEmpty(sb, "签发机关：", resp.optString("Authority"));
            appendIfNotEmpty(sb, "有效期限：", resp.optString("ValidDate"));

            if (!TextUtils.isEmpty(resp.optString("AdvancedInfo"))) {
                sb.append("\nAdvancedInfo：").append(resp.optString("AdvancedInfo")).append("\n");
            }

            sb.append("\nRequestId：").append(resp.optString("RequestId"));
            return sb.toString();

        } catch (Exception e) {
            return "JSON 解析失败：" + e.getMessage() + "\n原文：\n" + json;
        }
    }

    private void appendIfNotEmpty(StringBuilder sb, String label, String value) {
        if (!TextUtils.isEmpty(value)) {
            sb.append(label).append(value).append("\n");
        }
    }

    /** 权限申请结果处理 */
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQ_CAMERA_PERMISSION) {

            if (grantResults.length > 0 &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                openCamera();
            } else {
                Toast.makeText(this, "未授予相机权限", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
