package com.itxinfei.eldercare.controller;

import cn.hutool.core.date.LocalDateTimeUtil;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.ContractDto;
import com.itxinfei.eldercare.service.ContractService;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.vo.ContractVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

/**
 * 合同 Controller
 */
@RestController
@RequestMapping("/contract")
@Api(tags = "合同管理")
@Validated
public class ContractController {

    @Autowired
    private ContractService contractService;

    /**
     * 根据合同id查询合同信息
     * @param id 合同id
     * @return 合同信息
     */
    @GetMapping("/{id}")
    @ApiOperation(value = "根据合同id查询合同信息")
    public ResponseResult<ContractVo> getById(@PathVariable Long id) {
        ContractVo contract = contractService.getById(id);
        return ResponseResult.success(contract);
    }

    /**
     * 更新合同信息
     * @param contractDto 合同信息
     * @return 操作结果
     */
    @PutMapping
    @ApiOperation(value = "更新合同信息")
    public ResponseResult update(@Valid @RequestBody ContractDto contractDto) {
        contractService.update(contractDto);
        return ResponseResult.success();
    }

    /**
     * 根据合同id删除合同信息
     * @param id 合同id
     * @return 操作结果
     */
    @DeleteMapping("/{id}")
    @ApiOperation(value = "根据合同id删除合同信息")
    public ResponseResult deleteById(@PathVariable Long id) {
        contractService.deleteById(id);
        return ResponseResult.success();
    }

    /**
     * 分页查询合同信息
     * @return 分页结果
     */
    @GetMapping("/list")
    @ApiOperation(value = "分页查询合同信息")
    @ApiImplicitParams({
            @ApiImplicitParam(name = "pageNum", value = "页码", required = true, dataType = "int", paramType = "query"),
            @ApiImplicitParam(name = "pageSize", value = "每页数量", required = true, dataType = "int", paramType = "query"),
            @ApiImplicitParam(name = "contractNo", value = "合同编号", required = false, dataType = "String", paramType = "query"),
            @ApiImplicitParam(name = "elderName", value = "老人姓名", required = false, dataType = "String", paramType = "query"),
            @ApiImplicitParam(name = "status", value = "状态", required = false, dataType = "int", paramType = "query"),
            @ApiImplicitParam(name = "startTime", value = "开始时间", required = false, dataType = "long", paramType = "query"),
            @ApiImplicitParam(name = "endTime", value = "结束时间", required = false, dataType = "long", paramType = "query")
    })
    public ResponseResult<PageResponse<ContractVo>> selectByPage(Integer pageNum,
                                                                 Integer pageSize,
                                                                 String contractNo,
                                                                 String elderName,
                                                                 Integer status,
                                                                 Long startTime,
                                                                 Long endTime) {
        PageResponse<ContractVo> pageInfo = contractService.selectByPage(pageNum, pageSize, contractNo, elderName, status, ObjectUtil.isEmpty(startTime)? null : LocalDateTimeUtil.of(startTime), ObjectUtil.isEmpty(endTime)? null : LocalDateTimeUtil.of(endTime));
        return ResponseResult.success(pageInfo);
    }
}

