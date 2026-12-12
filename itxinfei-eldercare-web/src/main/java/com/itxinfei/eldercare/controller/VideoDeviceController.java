package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.VideoDeviceDto;
import com.itxinfei.eldercare.service.VideoDeviceService;
import com.itxinfei.eldercare.vo.VideoDeviceVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

/**
 * 视频监控设备控制器。
 * <p>
 * 维护视频监控设备台账、播放地址与平台类型；平台凭证配置后可直接使用
 * streamUrl 完成播放，未配置时仅作为设备管理框架。
 */
@Slf4j
@Api(tags = "视频监控")
@RestController
@Validated
@RequestMapping("/videoDevice")
public class VideoDeviceController {

    @Resource
    private VideoDeviceService videoDeviceService;

    /**
     * 分页查询视频设备。
     *
     * @param pageNum    页码
     * @param pageSize   每页数量
     * @param deviceName 设备名称（模糊）
     * @param location   安装位置（模糊）
     * @param platform   视频平台类型
     * @return 分页结果
     */
    @ApiOperation(value = "分页查询视频设备")
    @GetMapping("/page")
    public ResponseResult<PageResponse<VideoDeviceVo>> page(@RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                                            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
                                                            String deviceName, String location, String platform) {
        return ResponseResult.success(videoDeviceService.page(pageNum, pageSize, deviceName, location, platform));
    }

    /**
     * 新增视频设备。
     *
     * @param videoDeviceDto 视频设备
     * @return 操作结果
     */
    @ApiOperation(value = "新增视频设备")
    @PostMapping
    public ResponseResult insert(@Valid @RequestBody VideoDeviceDto videoDeviceDto) {
        videoDeviceService.insert(videoDeviceDto);
        return ResponseResult.success();
    }

    /**
     * 修改视频设备。
     *
     * @param id             主键
     * @param videoDeviceDto 视频设备
     * @return 操作结果
     */
    @ApiOperation(value = "修改视频设备")
    @PutMapping("/{id}")
    public ResponseResult update(@PathVariable("id") Long id, @Valid @RequestBody VideoDeviceDto videoDeviceDto) {
        videoDeviceService.update(id, videoDeviceDto);
        return ResponseResult.success();
    }

    /**
     * 删除视频设备。
     *
     * @param id 主键
     * @return 操作结果
     */
    @ApiOperation(value = "删除视频设备")
    @DeleteMapping("/{id}")
    public ResponseResult delete(@PathVariable("id") Long id) {
        videoDeviceService.delete(id);
        return ResponseResult.success();
    }

    /**
     * 查询视频设备详情。
     *
     * @param id 主键
     * @return 视频设备
     */
    @ApiOperation(value = "查询视频设备详情")
    @GetMapping("/{id}")
    public ResponseResult<VideoDeviceVo> detail(@PathVariable("id") Long id) {
        return ResponseResult.success(videoDeviceService.detail(id));
    }
}
