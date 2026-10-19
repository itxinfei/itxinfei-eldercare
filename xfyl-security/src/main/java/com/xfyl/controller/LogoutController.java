package com.xfyl.controller;

import com.github.xiaoymin.knife4j.annotations.ApiOperationSupport;
import com.xfyl.base.ResponseResult;
import com.xfyl.service.LogoutService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 *  退出接口
 */
@RestController
@Api(tags = "用户退出")
@RequestMapping("security")
public class LogoutController {

    @Autowired
    LogoutService logoutService;


    @PostMapping("logout")
    @ApiOperation(value = "用户退出",notes = "用户退出")
    public ResponseResult<Boolean> login(){
        return ResponseResult.success(logoutService.logout());
    }
}
