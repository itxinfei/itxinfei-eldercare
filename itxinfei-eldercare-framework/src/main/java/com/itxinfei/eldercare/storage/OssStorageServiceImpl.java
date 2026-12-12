package com.itxinfei.eldercare.storage;

import com.aliyun.oss.ClientException;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.model.CannedAccessControlList;
import com.aliyun.oss.model.DeleteObjectsRequest;
import com.aliyun.oss.model.PutObjectRequest;
import com.aliyun.oss.model.PutObjectResult;
import com.google.common.collect.Lists;
import com.itxinfei.eldercare.properties.AliOssConfigProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.List;

/**
 * 阿里云 OSS 存储实现。
 * <p>
 * 复用 {@code OssAliyunAutoConfig} 注入的 OSS 客户端与 {@link AliOssConfigProperties} 配置；
 * 上传失败仅记录告警不抛出，与既有启动容错策略保持一致（凭证失效时上传不可用但不阻断应用）。
 */
@Slf4j
@Component
public class OssStorageServiceImpl implements StorageService {

    /**
     * URL 前缀规则：https://{bucketName}.{endpoint}/
     */
    private static final String URL_PREFIX = "https://";

    @Autowired
    private OSS ossClient;

    @Autowired
    private AliOssConfigProperties aliOssConfigProperties;

    @Override
    public String upload(InputStream inputStream, String objectName) {
        if (inputStream == null) {
            log.error("上传文件：objectName={} 文件流为空", objectName);
            return getUrl(objectName);
        }
        log.info("OSS文件上传开始：{}", objectName);
        try {
            String bucketName = aliOssConfigProperties.getBucketName();
            PutObjectRequest request = new PutObjectRequest(bucketName, objectName, inputStream);
            PutObjectResult result = ossClient.putObject(request);
            // 设置权限(公开读)
            ossClient.setBucketAcl(bucketName, CannedAccessControlList.PublicRead);
            if (result != null) {
                log.info("OSS文件上传成功：{}", objectName);
            }
        } catch (OSSException oe) {
            log.error("OSS文件上传错误:{}", oe);
        } catch (ClientException ce) {
            log.error("OSS文件上传客户端错误:{}", ce);
        }
        return getUrl(objectName);
    }

    @Override
    public void delete(String objectName) {
        // 兼容传入完整访问 URL 的场景（RoomTypeServiceImpl 等历史调用点存的是 URL）
        String key = objectName.startsWith(URL_PREFIX) ? objectName.replace(getUrlPrefix(), "") : objectName;
        List<String> keys = Lists.newArrayList(key);
        ossClient.deleteObjects(new DeleteObjectsRequest(aliOssConfigProperties.getBucketName()).withKeys(keys));
    }

    @Override
    public String getUrl(String objectName) {
        return getUrlPrefix() + objectName;
    }

    @Override
    public boolean doesExist(String objectName) {
        return ossClient.doesObjectExist(aliOssConfigProperties.getBucketName(), objectName);
    }

    /**
     * 拼接 URL 前缀：https://{bucketName}.{endpoint}/
     *
     * @return 前缀
     */
    private String getUrlPrefix() {
        return URL_PREFIX + aliOssConfigProperties.getBucketName() + "." + aliOssConfigProperties.getEndpoint() + "/";
    }

}
