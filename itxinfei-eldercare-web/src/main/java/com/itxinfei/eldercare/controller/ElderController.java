
package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.NursingElderDto;
import com.itxinfei.eldercare.service.ElderService;
import com.itxinfei.eldercare.vo.retreat.ElderVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.List;

/**
 * 客户老人关联 Controller
 */
@RestController
@RequestMapping("/elder")
@Api(tags = "老人")
@Validated
public class ElderController {

    @Resource
    private ElderService elderService;

    /**
     * 列表
     */
    @GetMapping("/selectList")
    @ApiOperation(value = "列表")
    public ResponseResult selectList() {
        List<ElderVo> elderVos = elderService.selectList();
        return ResponseResult.success(elderVos);
    }


    /**
     * 选择老人列表
     */
    @GetMapping("/selectListByPage")
    @ApiOperation(value = "选择老人列表")
    public ResponseResult selectListByPage(@RequestParam(required = false) String name,
                                           @RequestParam(required = false) String idCardNo,
                                           @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                           @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        PageResponse pageResponse = elderService.selectListByPage(name,idCardNo,pageNum,pageSize);
        return ResponseResult.success(pageResponse);
    }

    /**
     * 设置护理员
     * @param nursingElders
     */
    @PutMapping("/setNursing")
    @ApiOperation(value = "设置护理员", notes = "设置护理员")
    public ResponseResult setNursing(@Valid @RequestBody List<NursingElderDto> nursingElders) {
        elderService.setNursing(nursingElders);
        return ResponseResult.success();
    }


    @GetMapping("/selectByIdCard")
    @ApiOperation(value = "身份证号", notes = "身份证号")
    public ResponseResult selectByIdCard(@RequestParam String  idCard) {
        return ResponseResult.success(elderService.selectByIdCard(idCard));
    }
}


