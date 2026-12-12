package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.Balance;
import org.apache.ibatis.annotations.Mapper;

import java.math.BigDecimal;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;


/**
 * BalanceMapper接口
 */
@Mapper
public interface BalanceMapper {
    /**
     * 根据id删除余额信息
     * @param id 余额id
     * @return 删除结果
     */
    int deleteByPrimaryKey(Long id);

    /**
     * 插入余额信息
     * @param record 余额信息
     * @return 插入结果
     */
    int insert(Balance record);

    /**
     * 选择性插入余额信息
     * @param record 余额信息
     * @return 插入结果
     */
    int insertSelective(Balance record);

    /**
     * 根据id选择余额信息
     * @param id 余额id
     * @return 余额信息
     */
    Balance selectByPrimaryKey(Long id);

    /**
     * 根据id选择性更新余额信息
     * @param record 余额信息
     * @return 更新结果
     */
    int updateByPrimaryKeySelective(Balance record);

    /**
     * 根据id更新余额信息
     * @param record 余额信息
     * @return 更新结果
     */
    int updateByPrimaryKey(Balance record);

    @Select("select * from balance where elder_id = #{elderId}")
    Balance selectByElderId(Long elderId);

    /**
     * 原子增减预交款余额（SQL 级别加减，避免并发读-改-写丢失更新）。
     * amount 为正表示充值，为负表示扣减。
     * @param elderId 老人id
     * @param amount 增减金额（可正可负）
     * @return 受影响行数
     */
    int incrementPrepaid(@Param("elderId") Long elderId, @Param("amount") BigDecimal amount);

    /**
     * 分页查询余额信息
     * @param bedNo 床位号
     * @param elderName 老人姓名
     * @return 余额信息列表
     */
    Page<Balance> page(@Param("bedNo")String bedNo, @Param("elderName")String elderName);

}
