package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.ConsentRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 健康数据单独同意授权记录 Mapper（14.5.106 / FR-3.28.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface ConsentRecordMapper {

    /**
     * 按「主体 + 老人 + 用途」查当前授权记录（唯一键查询）。
     */
    ConsentRecord selectByKey(@Param("subjectType") String subjectType,
                              @Param("subjectId") Long subjectId,
                              @Param("elderId") Long elderId,
                              @Param("purpose") String purpose);

    /**
     * 统计老人某用途的有效单独同意（status=1 且未到期）。
     *
     * @return 有效授权条数
     */
    int countValid(@Param("elderId") Long elderId,
                   @Param("purpose") String purpose);

    /**
     * 按条件分页列表（管理端授权管理页）。
     * 返回 PageHelper 的 Page（继承 ArrayList），便于直接拿分页信息。
     */
    Page<ConsentRecord> selectPage(ConsentRecord query);

    ConsentRecord selectById(@Param("id") Long id);

    int insert(ConsentRecord record);

    /**
     * 乐观锁更新状态：仅当版本号匹配时更新，返回受影响行数。
     * 并发重复操作由调用方按 0 行判定为「状态已变更」。
     */
    int updateState(@Param("id") Long id,
                    @Param("version") Integer version,
                    @Param("status") Integer status,
                    @Param("consentVersion") String consentVersion,
                    @Param("dataScope") String dataScope,
                    @Param("contentHash") String contentHash,
                    @Param("grantTime") LocalDateTime grantTime,
                    @Param("withdrawTime") LocalDateTime withdrawTime,
                    @Param("updateBy") Long updateBy);
}
