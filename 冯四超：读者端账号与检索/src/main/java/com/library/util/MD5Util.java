package com.library.util;

import java.io.UnsupportedEncodingException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * MD5 工具类。
 *
 * <p>库内 reader.password 与 admin.password 均存放 MD5(明文) 的 32 位小写十六进制，
 * SQL 初始化数据与 Java 注册/登录必须算法一致，否则校验永远失败。</p>
 *
 * <p>本类只做摘要，不负责加盐。加盐位留给后续版本，当前课程设计要求范围内不加盐。</p>
 */
public final class MD5Util {

    private MD5Util() {
    }

    /**
     * 把明文加密成 32 位小写十六进制 MD5。
     *
     * @param plainText 明文密码，不能为 null
     * @return 32 位小写十六进制字符串
     * @throws IllegalArgumentException 明文为 null 时抛出
     */
    public static String encrypt(String plainText) {
        if (plainText == null) {
            throw new IllegalArgumentException("待加密的明文不能为 null");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] bytes = digest.digest(plainText.getBytes("UTF-8"));
            return toHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前 JDK 不支持 MD5 算法", e);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("当前 JDK 不支持 UTF-8 编码", e);
        }
    }

    /**
     * 判断明文与已加密的摘要是否一致，用于登录校验。
     *
     * @param plainText 用户输入的明文
     * @param cipher    数据库中存放的 32 位摘要
     * @return true 表示匹配
     */
    public static boolean matches(String plainText, String cipher) {
        if (plainText == null || cipher == null) {
            return false;
        }
        return encrypt(plainText).equalsIgnoreCase(cipher.trim());
    }

    /**
     * 字节数组转十六进制字符串，固定两位小写。
     *
     * @param bytes 摘要字节
     * @return 十六进制文本
     */
    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xFF;
            if (value < 16) {
                sb.append('0');
            }
            sb.append(Integer.toHexString(value));
        }
        return sb.toString();
    }
}
