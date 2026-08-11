package com.zzyl.controller.customer;

import com.zzyl.base.ResponseResult;
import com.zzyl.dto.AiChatDto;
import com.zzyl.service.AiChatService;
import com.zzyl.vo.AiChatVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;

/**
 * AI 智能助手控制器（家属端）。
 * <p>
 * 家属端入口，登录后即可向智能助手提问，回答内容与知识库一致。
 */
@Slf4j
@Api(tags = "家属端-智能助手")
@RestController
@Validated
@RequestMapping("/customer/ai")
public class CustomerAiChatController {

    @Resource
    private AiChatService aiChatService;

    /**
     * 智能对话。
     *
     * @param aiChatDto 对话请求
     * @return 回答结果
     */
    @ApiOperation(value = "智能对话")
    @PostMapping("/chat")
    public ResponseResult<AiChatVo> chat(@Valid @RequestBody AiChatDto aiChatDto) {
        return ResponseResult.success(aiChatService.chat(aiChatDto));
    }
}
