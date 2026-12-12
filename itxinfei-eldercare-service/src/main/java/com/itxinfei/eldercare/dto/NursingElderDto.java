package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.util.List;

@Data
public class NursingElderDto extends BaseDto {
    private Long id;

    @NotNull(message = "护理项目id列表不能为空")
    private List<Long> nursingIds;

    @NotNull(message = "老人id不能为空")
    private Long elderId;
}