package com.itxinfei.eldercare.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.service.AssessmentLinkService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.AssessmentLinkVo;
import com.itxinfei.eldercare.vo.UserVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 评估结论联动控制器（管理端，14.5 FR-3.30.03）。
 * <p>
 * 接口按需求 F03 口径：POST /assessment/{id}/link-plan、GET /assessment/{id}/trace、
 * POST /assessment/{id}/notify；另补 POST /{id}/link-confirm（状态机确认）与
 * POST /{id}/link-rebuild（手动重算）。本卡不新增鉴权，复用 FR-3.01。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Api(tags = "评估结论联动")
@RestController
@Validated
@RequestMapping("/assessment")
public class AssessmentLinkController {

    @Resource
    private AssessmentLinkService linkService;

    /**
     * 联动链留痕追溯（含历史版本，当前有效排最前）。
     */
    @ApiOperation(value = "联动留痕追溯")
    @GetMapping("/{id}/trace")
    public ResponseResult<List<AssessmentLinkVo>> trace(@PathVariable("id") Long id) {
        return ResponseResult.success(linkService.trace(id));
    }

    /**
     * 生成联动建议（按 assessmentId 幂等）。
     */
    @ApiOperation(value = "生成联动建议")
    @OperationLog(module = "能力评估", operation = "生成联动建议")
    @PostMapping("/{id}/link-plan")
    public ResponseResult<Long> linkPlan(@PathVariable("id") Long id) {
        return ResponseResult.success(linkService.linkPlan(id, operatorId(), operatorName()));
    }

    /**
     * 确认联动建议（仅置状态留痕，不落既有计划表）。
     */
    @ApiOperation(value = "确认联动建议")
    @OperationLog(module = "能力评估", operation = "确认联动建议")
    @PostMapping("/{id}/link-confirm")
    public ResponseResult<Void> confirm(@PathVariable("id") Long id) {
        linkService.confirm(id, operatorId(), operatorName());
        return ResponseResult.success();
    }

    /**
     * 手动重算（旧记录置历史，不静默覆盖）。
     */
    @ApiOperation(value = "重新联动")
    @OperationLog(module = "能力评估", operation = "重新联动")
    @PostMapping("/{id}/link-rebuild")
    public ResponseResult<Long> rebuild(@PathVariable("id") Long id) {
        return ResponseResult.success(linkService.rebuild(id, operatorId(), operatorName()));
    }

    /**
     * 标记已告知（校验单独同意授权，仅置状态位，不真发消息）。
     */
    @ApiOperation(value = "标记已告知")
    @OperationLog(module = "能力评估", operation = "标记已告知")
    @PostMapping("/{id}/notify")
    public ResponseResult<Void> notify(@PathVariable("id") Long id) {
        linkService.notify(id, operatorId(), operatorName());
        return ResponseResult.success();
    }

    private Long operatorId() {
        Long id = UserThreadLocal.getMgtUserId();
        if (id == null) {
            throw new BaseException("未获取到操作人信息，请重新登录");
        }
        return id;
    }

    private String operatorName() {
        String subject = UserThreadLocal.getSubject();
        if (StrUtil.isBlank(subject)) {
            return null;
        }
        try {
            UserVo user = JSONUtil.toBean(subject, UserVo.class);
            if (user == null) {
                return null;
            }
            return StrUtil.isNotBlank(user.getNickName()) ? user.getNickName() : user.getRealName();
        } catch (Exception e) {
            log.warn("解析当前用户姓名失败", e);
            return null;
        }
    }
}
