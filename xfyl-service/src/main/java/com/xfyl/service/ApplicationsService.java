package com.xfyl.service;


import com.xfyl.base.ResponseResult;
import com.xfyl.dto.ApplicationsDto;
import com.xfyl.vo.ApplicationsVo;

/**
* <p>
* applications Service 接口
* </p>
*
* @author itheima
*/
public interface ApplicationsService {

    /**
     * 分页查询我的申请
     * @param applicationsDto
     * @return
     */
    ResponseResult<ApplicationsVo> selectByPage(ApplicationsDto applicationsDto);

}