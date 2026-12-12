package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.DictDataDto;
import com.itxinfei.eldercare.dto.DictTypeDto;
import com.itxinfei.eldercare.entity.DictData;
import com.itxinfei.eldercare.entity.DictType;
import com.itxinfei.eldercare.service.DictConfigService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.List;

/**
 * 数据字典 Controller（14.5.90 / FR-3.21.01）
 * 权限码建议：dict:type:list/add/edit/remove、dict:data:list/add/edit/remove
 * （项目当前用拦截器鉴权，未启用方法级注解）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/dict")
@Api(tags = "数据字典")
@Validated
public class DictConfigController {

    @Resource
    private DictConfigService dictConfigService;

    // ---------- 字典类型 ----------

    @GetMapping("/type/page")
    @ApiOperation(value = "字典类型分页")
    public ResponseResult typePage(DictType query,
                                   @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                   @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        PageResponse<DictType> page = dictConfigService.typePage(query, pageNum, pageSize);
        return ResponseResult.success(page);
    }

    @GetMapping("/type/{id}")
    @ApiOperation(value = "字典类型详情")
    public ResponseResult typeGetInfo(@PathVariable Long id) {
        return ResponseResult.success(dictConfigService.typeGetById(id));
    }

    @PostMapping("/type")
    @ApiOperation(value = "新增字典类型")
    public ResponseResult typeAdd(@Valid @RequestBody DictTypeDto dto) {
        dictConfigService.typeSave(dto);
        return ResponseResult.success("已保存");
    }

    @PutMapping("/type")
    @ApiOperation(value = "修改字典类型")
    public ResponseResult typeEdit(@Valid @RequestBody DictTypeDto dto) {
        dictConfigService.typeUpdate(dto);
        return ResponseResult.success("已保存");
    }

    @DeleteMapping("/type/{ids}")
    @ApiOperation(value = "删除字典类型（逻辑删除）")
    public ResponseResult typeRemove(@PathVariable Long[] ids) {
        dictConfigService.typeRemove(ids);
        return ResponseResult.success("已删除");
    }

    // ---------- 字典数据 ----------

    @GetMapping("/data/page")
    @ApiOperation(value = "字典数据分页")
    public ResponseResult dataPage(DictData query,
                                   @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                   @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        PageResponse<DictData> page = dictConfigService.dataPage(query, pageNum, pageSize);
        return ResponseResult.success(page);
    }

    @GetMapping("/data/{id}")
    @ApiOperation(value = "字典数据详情")
    public ResponseResult dataGetInfo(@PathVariable Long id) {
        return ResponseResult.success(dictConfigService.dataGetById(id));
    }

    @PostMapping("/data")
    @ApiOperation(value = "新增字典数据")
    public ResponseResult dataAdd(@Valid @RequestBody DictDataDto dto) {
        dictConfigService.dataSave(dto);
        return ResponseResult.success("已保存");
    }

    @PutMapping("/data")
    @ApiOperation(value = "修改字典数据")
    public ResponseResult dataEdit(@Valid @RequestBody DictDataDto dto) {
        dictConfigService.dataUpdate(dto);
        return ResponseResult.success("已保存");
    }

    @DeleteMapping("/data/{ids}")
    @ApiOperation(value = "删除字典数据（逻辑删除）")
    public ResponseResult dataRemove(@PathVariable Long[] ids) {
        dictConfigService.dataRemove(ids);
        return ResponseResult.success("已删除");
    }

    @GetMapping("/data/list")
    @ApiOperation(value = "按类型取启用字典数据（供各模块下拉复用）")
    public ResponseResult dataListByType(@RequestParam String dictType) {
        List<DictData> list = dictConfigService.dataListByType(dictType);
        return ResponseResult.success(list);
    }
}
