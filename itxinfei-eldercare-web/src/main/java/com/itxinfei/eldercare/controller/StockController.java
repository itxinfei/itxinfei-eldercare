package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.MaterialStock;
import com.itxinfei.eldercare.service.MaterialStockService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.Map;

/**
 * 库存查询 Controller（FR-3.19.03 / 14.5.89；实时读 stock_suggested，口径待 Q-171）
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/stock")
@Api(tags = "库存查询")
@Validated
public class StockController {

    @Resource
    private MaterialStockService materialStockService;

    @GetMapping("/page")
    @ApiOperation(value = "实时库存分页")
    public ResponseResult<PageResponse<MaterialStock>> page(MaterialStock query,
                                                             @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                             @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(materialStockService.stockPage(query, pageNum, pageSize));
    }

    @GetMapping("/warning")
    @ApiOperation(value = "低库存预警列表（quantity <= safety_stock）")
    public ResponseResult<PageResponse<MaterialStock>> warning(MaterialStock query,
                                                                @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                                @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(materialStockService.warningPage(query, pageNum, pageSize));
    }

    @GetMapping("/statistics")
    @ApiOperation(value = "库存统计（按仓库 / 分类汇总 + 预警条数）")
    public ResponseResult<Map<String, Object>> statistics() {
        return ResponseResult.success(materialStockService.statistics());
    }
}
