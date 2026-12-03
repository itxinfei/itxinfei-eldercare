package com.itxinfei.xfyl.controller;


import com.itxinfei.xfyl.base.ResponseResult;
import com.itxinfei.xfyl.dto.ApplicationsDto;
import com.itxinfei.xfyl.service.ApplicationsService;
import com.itxinfei.xfyl.utils.UserThreadLocal;
import com.itxinfei.xfyl.vo.ApplicationsVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
* <p>
* applications 控制器实现
* </p>
*
* @author xfyl
*/
@RestController
@RequestMapping("/applications")
@Api(tags = "我的申请")
@Validated
public class ApplicationsController {

    @Autowired
    private ApplicationsService applicationsService;

    @PostMapping("/selectByPage")
    @ApiOperation(value = "查询我的申请")
    public ResponseResult<ApplicationsVo> selectByPage(@RequestBody ApplicationsDto applicationsDto){

        Long mgtUserId = UserThreadLocal.getMgtUserId();
        applicationsDto.setApplicatId(mgtUserId);
        return applicationsService.selectByPage(applicationsDto);
    }

}
