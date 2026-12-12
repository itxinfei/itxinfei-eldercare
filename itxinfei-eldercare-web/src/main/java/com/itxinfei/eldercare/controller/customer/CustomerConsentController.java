package com.itxinfei.eldercare.controller.customer;

import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.ConsentGrantDto;
import com.itxinfei.eldercare.entity.ConsentRecord;
import com.itxinfei.eldercare.service.ConsentService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 家属端个人信息授权（FR-3.28.01 / 14.5.106，Q-212「家属端为主」）。
 *
 * <p>由 {@code UserInterceptor} 校验小程序登录态并解析会员身份；
 * 授权主体固定为 family（会员 id），且必须已绑定该老人（ElderOwnershipGuard 归属校验）。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/customer/consent")
@Api(tags = "家属端个人信息授权")
@Validated
public class CustomerConsentController {

    @Resource
    private ConsentService consentService;

    @GetMapping("/list")
    @ApiOperation("我绑定老人的授权记录")
    public ResponseResult<List<ConsentRecord>> list(
            @ApiParam(value = "老人 id", required = true) @RequestParam Long elderId,
            @ApiParam(value = "用途编码") @RequestParam(required = false) String purpose) {
        return ResponseResult.success(consentService.listAccessible(elderId, purpose));
    }

    @PostMapping("/grant")
    @ApiOperation("授权（单独同意）")
    public ResponseResult<Void> grant(@RequestBody ConsentGrantDto dto) {
        consentService.grant(dto);
        return ResponseResult.success();
    }

    @PostMapping("/withdraw")
    @ApiOperation("撤回")
    public ResponseResult<Void> withdraw(@RequestBody ConsentGrantDto dto) {
        consentService.withdraw(dto);
        return ResponseResult.success();
    }
}
