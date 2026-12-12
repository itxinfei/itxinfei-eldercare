package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.BedCleanRecordSuggested;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.service.BedCleanService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.BedCleanRecordVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;

/**
 * 床位清洁交接控制器（管理端，14.5 FR-3.27.01）。
 * <p>
 * 清洁确认：仅「待打扫(3)」可 CAS 恢复「空闲(0)」；操作人取管理端登录用户。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Api(tags = "床位清洁")
@RestController
@Validated
@RequestMapping("/bed-clean")
public class BedCleanController {

    @Resource
    private BedCleanService bedCleanService;

    /**
     * 确认清洁完成。
     */
    @ApiOperation(value = "确认清洁完成")
    @OperationLog(module = "床位管理", operation = "确认清洁")
    @PostMapping("/confirm/{id}")
    public ResponseResult<Void> confirm(@PathVariable("id") Long id,
                                        @RequestParam(value = "remark", required = false) String remark) {
        Long operatorId = UserThreadLocal.getMgtUserId();
        if (operatorId == null) {
            throw new BaseException("未获取到操作人信息，请重新登录");
        }
        bedCleanService.confirmClean(id, operatorId, remark);
        return ResponseResult.success();
    }

    /**
     * 清洁留痕分页。
     */
    @ApiOperation(value = "清洁留痕分页")
    @GetMapping("/page")
    public ResponseResult<PageResponse<BedCleanRecordVo>> page(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            String keyword, String recordType, String startDate, String endDate) {
        BedCleanRecordSuggested query = new BedCleanRecordSuggested();
        query.setKeyword(keyword);
        query.setRecordType(recordType);
        query.setStartTime(parseDate(startDate));
        query.setEndTime(parseDate(endDate));
        return ResponseResult.success(bedCleanService.pageRecords(query, pageNum, pageSize));
    }

    private java.time.LocalDateTime parseDate(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String t = text.trim();
        try {
            // 兼容 "yyyy-MM-dd" 与 "yyyy-MM-dd HH:mm:ss" 两种传参
            if (t.length() == 10) {
                return java.time.LocalDate.parse(t).atStartOfDay();
            }
            return java.time.LocalDateTime.parse(t.replace(' ', 'T'));
        } catch (Exception e) {
            return null;
        }
    }
}
