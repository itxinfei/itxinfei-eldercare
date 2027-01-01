package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.entity.Applications;
import lombok.Data;

/**
 * @author itxinfei（心飞为你飞）
 */
@Data
public class ApplicationsVo extends Applications {

    /**
     * 单据流程状态
     */
    private Integer flowStatus;
}
