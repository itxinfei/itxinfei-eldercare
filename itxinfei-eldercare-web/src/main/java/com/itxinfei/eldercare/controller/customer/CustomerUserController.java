package com.itxinfei.eldercare.controller.customer;

import cn.hutool.core.date.LocalDateTimeUtil;
import com.aliyun.iot20180120.Client;
import com.aliyun.iot20180120.models.*;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.constant.Constants;
import com.itxinfei.eldercare.controller.BaseController;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.dto.UserLoginRequestDto;
import com.itxinfei.eldercare.security.ElderOwnershipGuard;
import com.itxinfei.eldercare.service.DeviceDataService;
import com.itxinfei.eldercare.service.MemberService;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.DeviceDataVo;
import com.itxinfei.eldercare.vo.LoginVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;

/**
 * <p>
 * 用户管理
 */
@Slf4j
@Api(tags = "客户管理")
@RestController
@RequestMapping("/customer/user")
@Validated
public class CustomerUserController extends BaseController {

    @Resource
    private MemberService memberService;

    @Resource
    private DeviceDataService deviceDataService;

    @Resource
    private org.springframework.data.redis.core.StringRedisTemplate stringRedisTemplate;

    /**
     * 修改点：注入老人归属校验器，用于健康监测接口的数据归属过滤
     */
    @Resource
    private ElderOwnershipGuard elderOwnershipGuard;

    /**
     * 修改点：注入单独同意服务，用于健康监测接口的授权校验（FR-3.28.01）
     */
    @Resource
    private com.itxinfei.eldercare.service.ConsentService consentService;

    @Resource
    private Client client;

    @Value("${itxinfei-eldercare.aliyun.iotInstanceId}")
    private String iotInstanceId;

    /**
     * C端用户登录--微信登录
     *
     * @param userLoginRequestDto 用户登录信息
     * @return 登录结果
     */
    @PostMapping("/login")
    @ApiOperation("登录")
    public ResponseResult<LoginVo> login(@Valid @RequestBody UserLoginRequestDto userLoginRequestDto) throws IOException {
        LoginVo login = memberService.login(userLoginRequestDto);
        return success(login);
    }

    /**
     * C端用户登出
     * 由 UserInterceptor 校验登录态后，按当前会员删除 Redis 在线 token 白名单，
     * 使该 token 立即失效（即使 JWT 尚未过期也无法再通过校验）。
     *
     * @return 操作结果
     */
    @PostMapping("/logout")
    @ApiOperation("登出")
    public ResponseResult<Void> logout() {
        Long userId = UserThreadLocal.getUserId();
        if (userId != null) {
            stringRedisTemplate.delete(Constants.CUSTOMER_USER_TOKEN_PREFIX + userId);
        }
        return success();
    }

    @GetMapping("/get-page")
    @ApiOperation(value = "获取设备数据分页结果", notes = "接收包含分页信息的请求参数，返回一个包含分页数据的Page<DeviceDataDto>对象")
    public ResponseResult<PageResponse<DeviceDataVo>> getDeviceDataPage(
            @ApiParam(value = "页码", required = true) @RequestParam("pageNum") Integer pageNum,
            @ApiParam(value = "每页大小", required = true) @RequestParam("pageSize") Integer pageSize,
            @ApiParam(value = "设备名称") @RequestParam(value = "deviceName", required = false) String deviceName,
            @ApiParam(value = "接入位置") @RequestParam(value = "accessLocation", required = false) String accessLocation,
            @ApiParam(value = "位置类型") @RequestParam(value = "locationType", required = false) Integer locationType,
            @ApiParam(value = "功能ID") @RequestParam(value = "functionId", required = false) String functionId,
            @ApiParam(value = "开始时间")  @RequestParam(required = false) Long startTime,
            @ApiParam(value = "结束时间")  @RequestParam(required = false) Long endTime,
            @ApiParam(value = "状态 0 正常 1 异常 2待处理 3已处理")  @RequestParam(required = false) Integer status) {
        // 修改点：健康监测数据属于敏感个人信息。原实现不校验 deviceName 归属，
        // 任意持有合法登录态的用户都能分页拉取全机构老人的体征数据（隐私泄露）。
        // 现要求必须指定 deviceName，且该设备必须绑定在当前会员的家人身上。
        assertDeviceAccessible(deviceName);
        // 修改点：叠加单独同意校验（FR-3.28.01 / Q-212「与」关系）——设备归属校验通过后，
        // 还须存在「体征监测」用途的有效单独同意，未取得则拒绝展示（实时生效）。
        consentService.assertDeviceDataViewable(deviceName);
        return ResponseResult.success(deviceDataService.getDeviceDataPage(pageNum, pageSize, status, deviceName, accessLocation, locationType, functionId, ObjectUtil.isEmpty(startTime)? null : LocalDateTimeUtil.of(startTime), ObjectUtil.isEmpty(endTime)? null : LocalDateTimeUtil.of(endTime)));
    }

    /**
     * 修改点：校验设备是否绑定在当前登录会员的家人身上。
     * <p>
     * 只允许家属查看自己绑定老人的设备数据，防止越权访问他人健康隐私。
     *
     * @param deviceName 设备名称
     * @throws BaseException 未指定设备、当前会员未绑定家人或设备不属于其家人时抛出
     */
    private void assertDeviceAccessible(String deviceName) {
        if (ObjectUtil.isEmpty(deviceName)) {
            throw new BaseException("请先选择要查看的设备");
        }
        List<Long> elderIds = elderOwnershipGuard.currentOwnedElderIds();
        if (elderIds.isEmpty()) {
            throw new BaseException("您还未绑定家人，无法查看健康监测数据");
        }
        List<String> accessibleDeviceNames = deviceDataService.selectDeviceNamesByElderIds(elderIds);
        if (accessibleDeviceNames == null || !accessibleDeviceNames.contains(deviceName)) {
            log.warn("拦截越权访问健康监测数据：ownedElderIds={}, 请求 deviceName={}", elderIds, deviceName);
            throw new BaseException("无权查看该设备的健康数据");
        }
    }

    /*@PostMapping("/QueryThingModelPublished")
    @ApiOperation(value = "查看指定产品的已发布物模型中的功能定义详情", notes = "查看指定产品的已发布物模型中的功能定义详情")
    public ResponseResult queryThingModelPublished(@RequestBody QueryThingModelPublishedRequest request) throws Exception {
        request.setIotInstanceId("iot-06z00frq8umvkx2");
        QueryThingModelPublishedResponse response = client.queryThingModelPublished(request);
        return ResponseResult.success(response.getBody().getData());
    }*/

    @PostMapping("/QueryDevicePropertyStatus")
    @ApiOperation(value = "查询指定设备的状态", notes = "查询指定设备的状态")
    public ResponseResult<QueryDevicePropertyStatusResponseBody.QueryDevicePropertyStatusResponseBodyData> QueryDevicePropertyStatus(@RequestBody QueryDevicePropertyStatusRequest request) throws Exception {
        // 修改点：设备属性直查接口原仅校验"设备是否存在"（existByDeviceName），不校验设备是否绑定当前会员家人，
        // 任意登录会员可查询全机构任意设备的实时属性（在线状态/体征），属越权探测。
        // 现复用 assertDeviceAccessible 统一做"设备必须绑定在当前会员的家人身上"的归属校验。
        if (request.getDeviceName() == null || !deviceDataService.existByDeviceName(request.getDeviceName())) {
            throw new BaseException("设备不存在或无权限查询");
        }
        assertDeviceAccessible(request.getDeviceName());
        // 修改点：实时属性含体征数据，同样要求「体征监测」单独同意（FR-3.28.01）
        consentService.assertDeviceDataViewable(request.getDeviceName());
        request.setIotInstanceId(iotInstanceId);
        QueryDevicePropertyStatusResponse deviceStatus = client.queryDevicePropertyStatus(request);
        return ResponseResult.success(deviceStatus.getBody().getData());
    }


    @GetMapping("/get-week-page")
    @ApiOperation(value = "按周获取设备数据分页结果", notes = "接收包含分页信息的请求参数，返回一个包含分页数据的Page<DeviceDataDto>对象")
    public ResponseResult<PageResponse<DeviceDataVo>> getDeviceWeekDataPage(
            @ApiParam(value = "页码", required = true) @RequestParam("pageNum") Integer pageNum,
            @ApiParam(value = "每页大小", required = true) @RequestParam("pageSize") Integer pageSize,
            @ApiParam(value = "设备名称") @RequestParam(value = "deviceName", required = false) String deviceName,
            @ApiParam(value = "接入位置") @RequestParam(value = "accessLocation", required = false) String accessLocation,
            @ApiParam(value = "位置类型") @RequestParam(value = "locationType", required = false) Integer locationType,
            @ApiParam(value = "功能ID") @RequestParam(value = "functionId", required = false) String functionId,
            @ApiParam(value = "开始时间")  @RequestParam(required = false) Long startTime,
            @ApiParam(value = "结束时间")  @RequestParam(required = false) Long endTime,
            @ApiParam(value = "状态 0 正常 1 异常 2待处理 3已处理")  @RequestParam(required = false) Integer status) {
        // 修改点：同 get-page，按设备归属校验，防止越权拉取他人体征周报；另叠加单独同意校验（FR-3.28.01）
        assertDeviceAccessible(deviceName);
        consentService.assertDeviceDataViewable(deviceName);
        return ResponseResult.success(deviceDataService.getDeviceWeekDataPage(pageNum, pageSize, status, deviceName, accessLocation, locationType, functionId, ObjectUtil.isEmpty(startTime)? null : LocalDateTimeUtil.of(startTime), ObjectUtil.isEmpty(endTime)? null : LocalDateTimeUtil.of(endTime)));
    }

}
