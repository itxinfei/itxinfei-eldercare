package com.xfyl.controller;

import com.github.xiaoymin.knife4j.annotations.ApiOperationSupport;
import com.xfyl.base.ResponseResult;
import com.xfyl.constant.SecurityConstant;
import com.xfyl.service.LoginService;
import com.xfyl.vo.UserVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 *  登录接口
 */
@RestController
@Api(tags = "用户登录")
@RequestMapping("security")
public class LoginController {

    @Autowired
    LoginService loginService;

    @PostMapping("login")
    @ApiOperation(value = "用户登录",notes = "用户登录")
    @ApiImplicitParam(name = "userVo",value = "登录对象",required = true,dataType = "UserVo")
    @ApiOperationSupport(includeParameters ={"userVo.username","userVo.password"} )
    public ResponseResult<UserVo> login(@RequestBody UserVo userVo){
        return ResponseResult.success(loginService.login(userVo));
    }

    @PostMapping("logout")
    @ApiOperation(value = "用户登出", notes = "服务端删除会话缓存，使 token 立即失效")
    public ResponseResult<Void> logout(
            @RequestHeader(value = SecurityConstant.USER_TOKEN, required = false) String userToken) {
        loginService.logout(userToken);
        return ResponseResult.success();
    }
}
