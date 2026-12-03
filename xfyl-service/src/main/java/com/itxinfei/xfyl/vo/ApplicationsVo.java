package com.itxinfei.xfyl.vo;

import com.itxinfei.xfyl.entity.Applications;
import lombok.Data;

/**
 * @author xfyl
 */
@Data
public class ApplicationsVo extends Applications {

    /**
     * 单据流程状态
     */
    private Integer flowStatus;
}
