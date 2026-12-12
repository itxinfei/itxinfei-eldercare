package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.entity.Applications;
import lombok.Data;

/**
 * @author itxinfei-eldercare
 */
@Data
public class ApplicationsVo extends Applications {

    /**
     * 单据流程状态
     */
    private Integer flowStatus;
}
