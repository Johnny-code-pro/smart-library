package com.library.util;

import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.FileUploadBase;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;

import javax.servlet.http.HttpServletRequest;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 封面图片上传工具（UTIL-01）。
 *
 * <p>三重校验，任一不通过直接抛 {@link UploadException}，不落盘：</p>
 * <ol>
 *   <li>扩展名白名单：只允许 jpg / jpeg / png。</li>
 *   <li>浏览器上报的 Content-Type 白名单：image/jpeg、image/png。</li>
 *   <li>文件头魔数校验：JPEG 前 3 字节 FF D8 FF，PNG 前 8 字节 89 50 4E 47 0D 0A 1A 0A。
 *       防止把 .exe 改名成 .jpg 骗过前两层。</li>
 * </ol>
 *
 * <p>通过校验后：文件名改为 UUID + 原扩展名，按日期分子目录存储，
 * 避免重名覆盖与单目录文件过多。返回的路径可直接写入 book.cover_path。</p>
 */
public final class FileUploadUtil {

    /** 允许的扩展名（小写，不含点） */
    private static final Set<String> ALLOWED_EXT = new HashSet<String>(
            Arrays.asList("jpg", "jpeg", "png"));

    /** 允许的 Content-Type */
    private static final Set<String> ALLOWED_CONTENT_TYPE = new HashSet<String>(
            Arrays.asList("image/jpeg", "image/png", "image/jpg", "image/pjpeg"));

    /** 单文件大小上限 2MB */
    public static final long MAX_SIZE = 2L * 1024 * 1024;

    /** 单次请求总量上限 6MB */
    private static final long MAX_REQUEST_SIZE = 6L * 1024 * 1024;

    /** 内存缓冲阈值，超过则写临时文件 */
    private static final int MEMORY_THRESHOLD = 512 * 1024;

    /** 图片最大边长（像素），超过视为异常图片拒绝 */
    public static final int MAX_DIMENSION = 4096;

    /** 图片最小边长（像素），防止 1x1 占位图 */
    public static final int MIN_DIMENSION = 60;

    /** 封面相对存放目录，与 book.cover_path 默认值保持一致 */
    public static final String COVER_SUB_DIR = "upload/cover";

    /** 头像相对存放目录，与 reader.avatar 的取值前缀保持一致 */
    public static final String AVATAR_SUB_DIR = "upload/avatar";

    private FileUploadUtil() {
    }

    /**
     * 解析 multipart 请求并保存封面图。
     *
     * @param request   multipart/form-data 请求
     * @param realPath  Web 应用根目录的绝对路径，通常传 getServletContext().getRealPath("/")
     * @return 可直接存库的相对路径，如 /upload/cover/20261208/3f2a1b9c4d5e6f708192a3b4c5d6e7f8.jpg
     * @throws UploadException 请求不是 multipart、未选文件、类型不符、超限等，message 为可直接展示给用户的中文提示
     */
    public static String saveCover(HttpServletRequest request, String realPath) {
        if (request == null) {
            throw new UploadException("请求对象为空，无法解析上传内容");
        }
        if (realPath == null || realPath.trim().length() == 0) {
            throw new UploadException("服务器未取到应用根目录，无法保存文件");
        }
        if (!ServletFileUpload.isMultipartContent(request)) {
            throw new UploadException("请求不是文件上传格式");
        }

        DiskFileItemFactory factory = new DiskFileItemFactory();
        factory.setSizeThreshold(MEMORY_THRESHOLD);

        ServletFileUpload upload = new ServletFileUpload(factory);
        upload.setFileSizeMax(MAX_SIZE);
        upload.setSizeMax(MAX_REQUEST_SIZE);
        upload.setHeaderEncoding("UTF-8");

        List<FileItem> items;
        try {
            items = upload.parseRequest(request);
        } catch (FileUploadBase.FileSizeLimitExceededException e) {
            throw new UploadException("图片超过 2MB，请压缩后再上传");
        } catch (FileUploadBase.SizeLimitExceededException e) {
            throw new UploadException("本次上传总大小超过 6MB");
        } catch (Exception e) {
            throw new UploadException("解析上传请求失败：" + e.getMessage());
        }

        for (FileItem item : items) {
            if (item.isFormField()) {
                continue;
            }
            String originalName = item.getName();
            if (originalName == null || originalName.trim().length() == 0) {
                continue;
            }
            return store(item, originalName, realPath, COVER_SUB_DIR);
        }
        throw new UploadException("请选择要上传的封面图片");
    }

    /**
     * 解析「头像上传」的 multipart 请求：同时取出普通表单字段与头像文件。
     *
     * <p>与 {@link #saveCover} 的区别：头像表单里还有「使用哪个默认头像」等字段，
     * 因此不能只返回文件路径；文件缺省是允许的（用户只切换默认头像时不上传文件）。</p>
     *
     * @param request  multipart 请求
     * @param realPath Web 应用根目录
     * @return 解析结果，包含表单字段与头像相对路径（未上传文件时路径为 null）
     * @throws UploadException 请求不是 multipart、文件类型不符或超限
     */
    public static UploadResult saveAvatar(HttpServletRequest request, String realPath) {
        if (request == null) {
            throw new UploadException("请求对象为空，无法解析上传内容");
        }
        if (realPath == null || realPath.trim().length() == 0) {
            throw new UploadException("服务器未取到应用根目录，无法保存文件");
        }
        if (!ServletFileUpload.isMultipartContent(request)) {
            throw new UploadException("请求不是文件上传格式");
        }

        DiskFileItemFactory factory = new DiskFileItemFactory();
        factory.setSizeThreshold(MEMORY_THRESHOLD);

        ServletFileUpload upload = new ServletFileUpload(factory);
        upload.setFileSizeMax(MAX_SIZE);
        upload.setSizeMax(MAX_REQUEST_SIZE);
        upload.setHeaderEncoding("UTF-8");

        java.util.Map<String, String> fields = new java.util.LinkedHashMap<String, String>();
        List<FileItem> items;
        try {
            items = upload.parseRequest(request);
        } catch (FileUploadBase.FileSizeLimitExceededException e) {
            throw new UploadException("图片超过 2MB，请压缩后再上传");
        } catch (FileUploadBase.SizeLimitExceededException e) {
            throw new UploadException("本次上传总大小超过 6MB");
        } catch (Exception e) {
            throw new UploadException("解析上传请求失败：" + e.getMessage());
        }

        String savedPath = null;
        for (FileItem item : items) {
            if (item.isFormField()) {
                fields.put(item.getFieldName(), getFieldValue(item));
                continue;
            }
            String originalName = item.getName();
            if (originalName == null || originalName.trim().length() == 0) {
                continue;
            }
            if (savedPath == null) {
                savedPath = store(item, originalName, realPath, AVATAR_SUB_DIR);
            }
        }
        return new UploadResult(fields, savedPath);
    }

    /**
     * 解析 multipart 请求中的普通表单字段，供 Servlet 与文件一起提交时使用。
     *
     * @param request multipart 请求
     * @return 字段名到值的 Map（同名字段取第一个）
     * @throws UploadException 解析失败
     */
    public static java.util.Map<String, String> readFormFields(HttpServletRequest request) {
        java.util.Map<String, String> fields = new java.util.LinkedHashMap<String, String>();
        if (request == null || !ServletFileUpload.isMultipartContent(request)) {
            return fields;
        }
        DiskFileItemFactory factory = new DiskFileItemFactory();
        factory.setSizeThreshold(MEMORY_THRESHOLD);
        ServletFileUpload upload = new ServletFileUpload(factory);
        upload.setSizeMax(MAX_REQUEST_SIZE);
        upload.setHeaderEncoding("UTF-8");
        try {
            List<FileItem> items = upload.parseRequest(request);
            for (FileItem item : items) {
                if (item.isFormField()) {
                    fields.put(item.getFieldName(), getFieldValue(item));
                }
            }
            return fields;
        } catch (Exception e) {
            throw new UploadException("解析表单字段失败：" + e.getMessage());
        }
    }

    /**
     * 按 UTF-8 读取一个普通表单字段的值。
     *
     * <p>commons-fileupload 的 {@code getString(String)} 会抛
     * {@link java.io.UnsupportedEncodingException}（受检异常），
     * 这里统一收敛成 {@link UploadException}，调用处不必层层声明。</p>
     *
     * @param item 表单字段项
     * @return 字段值，未填写时为空串
     */
    private static String getFieldValue(FileItem item) {
        try {
            return item.getString("UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new UploadException("解析表单字段失败：不支持的编码 UTF-8");
        }
    }

    /**
     * 执行三重校验并落盘。
     *
     * @param item         文件项
     * @param originalName 原始文件名
     * @param realPath     Web 应用根目录
     * @param subDir       相对存放目录，如 upload/cover、upload/avatar
     * @return 相对路径
     */
    private static String store(FileItem item, String originalName, String realPath, String subDir) {
        String ext = getExtension(originalName);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new UploadException("只支持 jpg / jpeg / png 格式的图片，当前文件：" + originalName);
        }

        String contentType = item.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPE.contains(contentType.toLowerCase())) {
            throw new UploadException("文件类型不合法，仅支持 JPEG 与 PNG 图片");
        }

        byte[] head = readHead(item, 8);
        if (!matchesMagic(head, ext)) {
            throw new UploadException("文件内容与扩展名不符，已拒绝上传");
        }

        checkImageSize(item);

        String dateDir = new java.text.SimpleDateFormat("yyyyMMdd").format(new java.util.Date());
        File dir = new File(realPath, subDir + File.separator + dateDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new UploadException("服务器创建上传目录失败，请检查磁盘权限");
        }

        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        File target = new File(dir, fileName);
        OutputStream out = null;
        InputStream in = null;
        try {
            in = item.getInputStream();
            out = new FileOutputStream(target);
            byte[] buffer = new byte[8192];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }
            out.flush();
        } catch (IOException e) {
            throw new UploadException("保存图片失败：" + e.getMessage());
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignore) {
                    // 关闭失败不影响已完成的写入
                }
            }
            if (out != null) {
                try {
                    out.close();
                } catch (IOException ignore) {
                    // 同上
                }
            }
        }
        return "/" + subDir + "/" + dateDir + "/" + fileName;
    }

    /**
     * 校验图片能否被正常解码以及尺寸是否在允许区间。
     * 魔数正确但内容损坏的图片、或超大尺寸图片（解压炸弹）在这里被拦下。
     *
     * @param item 文件项
     */
    private static void checkImageSize(FileItem item) {
        InputStream in = null;
        BufferedImage image;
        try {
            in = item.getInputStream();
            image = ImageIO.read(in);
        } catch (IOException e) {
            throw new UploadException("图片已损坏或格式不受支持，请重新导出后再上传");
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignore) {
                    // 仅读取尺寸，关闭异常可忽略
                }
            }
        }
        if (image == null) {
            throw new UploadException("图片已损坏或格式不受支持，请重新导出后再上传");
        }
        int width = image.getWidth();
        int height = image.getHeight();
        if (width < MIN_DIMENSION || height < MIN_DIMENSION) {
            throw new UploadException("图片尺寸过小（当前 " + width + "x" + height
                    + "，最小 " + MIN_DIMENSION + "x" + MIN_DIMENSION + "）");
        }
        if (width > MAX_DIMENSION || height > MAX_DIMENSION) {
            throw new UploadException("图片尺寸过大（当前 " + width + "x" + height
                    + "，最大 " + MAX_DIMENSION + "x" + MAX_DIMENSION + "）");
        }
    }

    /**
     * 读取文件头部若干字节用于魔数判断。
     *
     * @param item  文件项
     * @param count 需要读取的字节数
     * @return 实际读到的字节数组
     */
    private static byte[] readHead(FileItem item, int count) {
        InputStream in = null;
        try {
            in = item.getInputStream();
            byte[] buffer = new byte[count];
            int read = 0;
            while (read < count) {
                int n = in.read(buffer, read, count - read);
                if (n == -1) {
                    break;
                }
                read += n;
            }
            if (read < count) {
                byte[] shorter = new byte[read];
                System.arraycopy(buffer, 0, shorter, 0, read);
                return shorter;
            }
            return buffer;
        } catch (IOException e) {
            throw new UploadException("读取图片内容失败：" + e.getMessage());
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignore) {
                    // 仅读头部，关闭异常可忽略
                }
            }
        }
    }

    /**
     * 判断文件头是否符合扩展名对应的图片魔数。
     *
     * @param head 文件头字节
     * @param ext  扩展名
     * @return true 表示匹配
     */
    private static boolean matchesMagic(byte[] head, String ext) {
        if ("jpg".equals(ext) || "jpeg".equals(ext)) {
            return head.length >= 3
                    && (head[0] & 0xFF) == 0xFF
                    && (head[1] & 0xFF) == 0xD8
                    && (head[2] & 0xFF) == 0xFF;
        }
        if ("png".equals(ext)) {
            return head.length >= 8
                    && (head[0] & 0xFF) == 0x89
                    && (head[1] & 0xFF) == 0x50
                    && (head[2] & 0xFF) == 0x4E
                    && (head[3] & 0xFF) == 0x47
                    && (head[4] & 0xFF) == 0x0D
                    && (head[5] & 0xFF) == 0x0A
                    && (head[6] & 0xFF) == 0x1A
                    && (head[7] & 0xFF) == 0x0A;
        }
        return false;
    }

    /**
     * 取小写扩展名，无扩展名返回空串。
     *
     * @param fileName 文件名
     * @return 扩展名
     */
    private static String getExtension(String fileName) {
        if (fileName == null) {
            return "";
        }
        String name = fileName.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase();
    }

    /**
     * 头像上传的解析结果：表单字段 + 已落盘的头像路径。
     */
    public static final class UploadResult {

        /** 普通表单字段（未上传文件时也要能取到） */
        private final java.util.Map<String, String> fields;
        /** 头像相对路径，未上传文件时为 null */
        private final String avatarPath;

        UploadResult(java.util.Map<String, String> fields, String avatarPath) {
            this.fields = fields;
            this.avatarPath = avatarPath;
        }

        public java.util.Map<String, String> getFields() {
            return fields;
        }

        public String getField(String name) {
            return fields.get(name);
        }

        public String getAvatarPath() {
            return avatarPath;
        }
    }

    /**
     * 上传失败时抛出，message 为可直接展示给用户的中文提示。
     */
    public static class UploadException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        /**
         * 构造上传异常。
         *
         * @param message 中文提示
         */
        public UploadException(String message) {
            super(message);
        }
    }
}
