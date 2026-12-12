package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.dto.RetreatReqDto;
import com.itxinfei.eldercare.entity.Retreat;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * @author itxinfei-eldercare
 */
@Mapper
public interface RetreatMapper {

    void createRetreat(Retreat retreat);

    @Select("select * from retreat where retreat_code = #{code}")
    Retreat getRetreatByCode(String code);

    @Update("update retreat set flow_status = #{flowStatus} where id = #{id} ")
    void updateRetreatByFlowStatus(@Param("id") long id, @Param("flowStatus") Integer flowStatus);

    /**
     * 修改点：CAS 方式推进退住流程状态。
     * 仅当数据库中当前流程状态等于 expectFlowStatus 时才更新，返回受影响行数。
     * 用于防止同一退住单被并发/重复提交审批（重复推进会造成重复清算、重复退款等资损）。
     *
     * @param id               退住单id
     * @param expectFlowStatus 期望的当前流程状态
     * @param flowStatus       目标流程状态
     * @return 受影响行数，0 表示状态已被其他请求变更，本次应放弃
     */
    @Update("update retreat set flow_status = #{flowStatus} "
            + "where id = #{id} and flow_status = #{expectFlowStatus}")
    int casFlowStatus(@Param("id") long id,
                      @Param("expectFlowStatus") Integer expectFlowStatus,
                      @Param("flowStatus") Integer flowStatus);

    @Update("update retreat set status = #{status} where id = #{id}")
    void updateStatus(@Param("id") Long id,@Param("status") Integer status);

    /**
     * 修改点：CAS 方式变更退住单业务状态。
     * 仅当数据库中当前状态等于 expectStatus 时才更新，用于防止「算清费用」等终态操作被重复执行。
     *
     * @param id           退住单id
     * @param expectStatus 期望的当前状态
     * @param status       目标状态
     * @return 受影响行数，0 表示已被其他请求处理
     */
    @Update("update retreat set status = #{status} where id = #{id} and status = #{expectStatus}")
    int casStatus(@Param("id") Long id,
                  @Param("expectStatus") Integer expectStatus,
                  @Param("status") Integer status);

    void update(Retreat retreat);

    Page<Retreat> selectByPage(RetreatReqDto retreatReqDto);

    @Select("select * from retreat where elder_id = #{elderId} and status = 1")
    Retreat selectByElderId(Long elderId);

    @Select("select * from retreat where retreat_code = #{code} and status = 1")
    Retreat selectByCode(String code);

}
