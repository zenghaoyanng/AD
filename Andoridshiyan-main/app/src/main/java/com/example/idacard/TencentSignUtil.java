package com.example.idacard;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 用于生成腾讯云 API V3 版本的签名字符串（TC3-HMAC-SHA256）。
 *
 * 注意点：
 * 1、签名流程依赖的是 UTC 时间，需要根据时间戳手动转换。
 * 2、规范请求串里参与签名的头部必须与真实请求完全一致，否则验证无法通过。
 */
public class TencentSignUtil {

    /**
     * 构造最终要放入请求头的 Authorization 内容。
     * 组成部分包括：算法名、凭据范围、参与签名的头部、最终签名。
     */
    public static String buildAuthorization(String secretId,
                                            String secretKey,
                                            String service,
                                            String host,
                                            long timestamp,
                                            String payload) throws Exception {

        // 固定算法名称，不需要改动
        String algorithm = "TC3-HMAC-SHA256";

        // 从时间戳中计算出 UTC 日期（yyyy-MM-dd）
        String date = getUtcDate(timestamp);

        // 构造 CanonicalRequest
        String httpRequestMethod = "POST";
        String canonicalUri = "/";
        String canonicalQueryString = "";

        // canonicalHeaders 要用小写头字段名，并以换行结尾
        String canonicalHeaders =
                "content-type:application/json; charset=utf-8\n" +
                        "host:" + host + "\n";

        // headers 列表与 canonicalHeaders 一一对应
        String signedHeaders = "content-type;host";

        // 对请求体做 SHA256
        String hashedRequestPayload = sha256Hex(payload);

        // 拼接规范请求串
        String canonicalRequest =
                httpRequestMethod + "\n" +
                        canonicalUri + "\n" +
                        canonicalQueryString + "\n" +
                        canonicalHeaders + "\n" +
                        signedHeaders + "\n" +
                        hashedRequestPayload;

        // 构造待签名字符串 StringToSign
        String credentialScope = date + "/" + service + "/tc3_request";
        String hashedCanonicalRequest = sha256Hex(canonicalRequest);

        String stringToSign =
                algorithm + "\n" +
                        timestamp + "\n" +
                        credentialScope + "\n" +
                        hashedCanonicalRequest;

        // 生成派生密钥：依次计算 Date → Service → Signing
        byte[] secretDate = hmacSha256(("TC3" + secretKey).getBytes(StandardCharsets.UTF_8), date);
        byte[] secretService = hmacSha256(secretDate, service);
        byte[] secretSigning = hmacSha256(secretService, "tc3_request");

        // 使用最终派生密钥对 stringToSign 做 HMAC 得到最终签名
        String signature = bytesToHex(hmacSha256(secretSigning, stringToSign));

        // 组装成最终 Authorization 字符串
        return algorithm + " "
                + "Credential=" + secretId + "/" + credentialScope + ", "
                + "SignedHeaders=" + signedHeaders + ", "
                + "Signature=" + signature;
    }

    /**
     * 把时间戳（单位秒）转成 UTC 日期字符串，格式为 yyyy-MM-dd。
     */
    private static String getUtcDate(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date(timestamp * 1000));
    }

    /**
     * HMAC-SHA256 通用实现。
     */
    private static byte[] hmacSha256(byte[] key, String msg) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec keySpec = new SecretKeySpec(key, mac.getAlgorithm());
        mac.init(keySpec);
        return mac.doFinal(msg.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 对字符串做 SHA-256 后输出十六进制格式。
     */
    private static String sha256Hex(String s) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] result = digest.digest(s.getBytes(StandardCharsets.UTF_8));
        return bytesToHex(result);
    }

    /**
     * byte[] 转小写十六进制字符串。
     */
    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            String temp = Integer.toHexString(b & 0xff);
            if (temp.length() == 1) sb.append('0');
            sb.append(temp);
        }
        return sb.toString();
    }
}
