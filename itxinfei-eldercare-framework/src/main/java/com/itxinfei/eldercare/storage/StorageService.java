package com.itxinfei.eldercare.storage;

import java.io.InputStream;

/**
 * 对象存储抽象接口。
 * <p>
 * 解耦业务代码与具体存储厂商：当前仅提供阿里云 OSS 实现（{@code OssStorageServiceImpl}），
 * 后续如需更换 MinIO / 腾讯云 COS 等，只需新增实现类并替换注入，业务调用点无需改动。
 */
public interface StorageService {

    /**
     * 上传文件并返回可访问的完整 URL。
     *
     * @param inputStream 文件流
     * @param objectName  对象名（含目录前缀，如 image/xxx.jpg）
     * @return 文件访问 URL
     */
    String upload(InputStream inputStream, String objectName);

    /**
     * 删除对象。
     *
     * @param objectName 对象名或完整访问 URL（实现层自动剥离前缀）
     */
    void delete(String objectName);

    /**
     * 拼接对象访问 URL。
     *
     * @param objectName 对象名
     * @return 完整访问 URL
     */
    String getUrl(String objectName);

    /**
     * 判断对象是否存在。
     *
     * @param objectName 对象名
     * @return 是否存在
     */
    boolean doesExist(String objectName);

}
