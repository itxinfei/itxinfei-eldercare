package com.itxinfei.eldercare.controller.customer;

import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.AiChatDto;
import com.itxinfei.eldercare.service.AiChatService;
import com.itxinfei.eldercare.vo.AiChatVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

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
