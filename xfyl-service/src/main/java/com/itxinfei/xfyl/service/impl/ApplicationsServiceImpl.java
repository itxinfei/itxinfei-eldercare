package com.itxinfei.xfyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.itxinfei.xfyl.base.PageResponse;
import com.itxinfei.xfyl.base.ResponseResult;
import com.itxinfei.xfyl.dto.ApplicationsDto;
import com.itxinfei.xfyl.dto.PendingTasksDto;
import com.itxinfei.xfyl.entity.PendingTasks;
import com.itxinfei.xfyl.service.ApplicationsService;
import com.itxinfei.xfyl.vo.ApplicationsVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @author xfyl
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
