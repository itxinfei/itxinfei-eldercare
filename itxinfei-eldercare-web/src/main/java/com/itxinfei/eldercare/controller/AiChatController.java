package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.AiChatDto;
import com.itxinfei.eldercare.dto.AiKnowledgeDto;
import com.itxinfei.eldercare.service.AiChatService;
import com.itxinfei.eldercare.service.AiKnowledgeService;
import com.itxinfei.eldercare.vo.AiChatVo;
import com.itxinfei.eldercare.vo.AiKnowledgeVo;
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
 * AI 智能助手控制器（管理端）。
 * <p>
 * 提供智能对话与知识库管理能力。对话默认走 mock 模式（无需外部凭证），
 * 配置 dashscope api-key 后自动切换真实大模型。
 */
@Slf4j
@Api(tags = "AI 智能助手")
@RestController
@Validated
@RequestMapping("/ai")
public class AiChatController {

    @Resource
    private AiChatService aiChatService;

    @Resource
    private AiKnowledgeService aiKnowledgeService;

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

    /**
     * 分页查询知识条目。
     *
     * @param pageNum  页码
     * @param pageSize 每页数量
     * @param title    标题（模糊）
     * @param category 分类
     * @return 分页结果
     */
    @ApiOperation(value = "分页查询知识条目")
    @GetMapping("/knowledge/page")
    public ResponseResult<PageResponse<AiKnowledgeVo>> page(@RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                                            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
                                                            String title, String category) {
        return ResponseResult.success(aiKnowledgeService.page(pageNum, pageSize, title, category));
    }

    /**
     * 新增知识条目。
     *
     * @param aiKnowledgeDto 知识条目
     * @return 操作结果
     */
    @ApiOperation(value = "新增知识条目")
    @PostMapping("/knowledge")
    public ResponseResult insert(@Valid @RequestBody AiKnowledgeDto aiKnowledgeDto) {
        aiKnowledgeService.insert(aiKnowledgeDto);
        return ResponseResult.success();
    }

    /**
     * 修改知识条目。
     *
     * @param id             主键
     * @param aiKnowledgeDto 知识条目
     * @return 操作结果
     */
    @ApiOperation(value = "修改知识条目")
    @PutMapping("/knowledge/{id}")
    public ResponseResult update(@PathVariable("id") Long id, @Valid @RequestBody AiKnowledgeDto aiKnowledgeDto) {
        aiKnowledgeService.update(id, aiKnowledgeDto);
        return ResponseResult.success();
    }

    /**
     * 删除知识条目。
     *
     * @param id 主键
     * @return 操作结果
     */
    @ApiOperation(value = "删除知识条目")
    @DeleteMapping("/knowledge/{id}")
    public ResponseResult delete(@PathVariable("id") Long id) {
        aiKnowledgeService.delete(id);
        return ResponseResult.success();
    }

    /**
     * 查询知识条目详情。
     *
     * @param id 主键
     * @return 知识条目
     */
    @ApiOperation(value = "查询知识条目详情")
    @GetMapping("/knowledge/{id}")
    public ResponseResult<AiKnowledgeVo> detail(@PathVariable("id") Long id) {
        return ResponseResult.success(aiKnowledgeService.detail(id));
    }
}
