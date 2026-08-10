package com.zzyl.dto;

import com.zzyl.base.BaseDto;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

@Data
public class NursingElderDto extends BaseDto {
    private Long id;

    @NotNull(message = "护理项目id列表不能为空")
    private List<Long> nursingIds;

    @NotNull(message = "老人id不能为空")
    private Long elderId;
}