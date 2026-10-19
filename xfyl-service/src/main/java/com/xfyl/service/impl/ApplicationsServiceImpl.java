package com.xfyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.xfyl.base.PageResponse;
import com.xfyl.base.ResponseResult;
import com.xfyl.dto.ApplicationsDto;
import com.xfyl.dto.PendingTasksDto;
import com.xfyl.entity.PendingTasks;
import com.xfyl.service.ApplicationsService;
import com.xfyl.vo.ApplicationsVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @author itheima
 */
@Service
public class ApplicationsServiceImpl implements ApplicationsService {

    @Autowired
    private ActFlowCommServiceImpl actFlowCommService;

    /**
     * 分页查询我的申请
     * @param applicationsDto
     * @return
     */
    @Override
    public ResponseResult<ApplicationsVo> selectByPage(ApplicationsDto applicationsDto) {
        PendingTasksDto pendingTasksDto = BeanUtil.toBean(applicationsDto, PendingTasksDto.class);
        PageResponse<PendingTasks> pendingTasksPageResponse = actFlowCommService.myTaskInfoList(pendingTasksDto);
        return ResponseResult.success(pendingTasksPageResponse);
    }

}
