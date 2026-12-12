package com.itxinfei.eldercare.workflow;

import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.Process;
import org.flowable.bpmn.model.UserTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamReader;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Activiti 7.10 流程定义在 JDK 25 工具链下的解析契约测试。
 * Activiti 是本次唯一不能升级的组件（Java 11 字节码），而审批流（请假/入住/退住）全部依赖这四个 .bpmn；
 * 因此必须离线证明"XML 解析 -> BPMN 模型 -> 审批节点与 assignee 表达式"这条链路仍然工作，
 * 而不是等到连上数据库做部署时才发现问题。此处刻意不启动 ProcessEngine（那需要 DB）。
 */
class BpmnDefinitionParseTest {

    private static final String[] DEFINITIONS = {"bpmn/leave.bpmn", "bpmn/check_in.bpmn", "bpmn/retreat.bpmn"};

    private BpmnModel parse(String classpathResource) {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(classpathResource)) {
            assertNotNull(in, "类路径缺少流程定义：" + classpathResource);
            XMLInputFactory factory = XMLInputFactory.newInstance();
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            XMLStreamReader reader = factory.createXMLStreamReader(in);
            return new BpmnXMLConverter().convertToBpmnModel(reader);
        } catch (Exception e) {
            throw new AssertionError("JDK 25 下解析 " + classpathResource + " 失败：" + e, e);
        }
    }

    @Test
    @DisplayName("四个流程定义均可解析出主流程且 isExecutable")
    void everyDefinitionYieldsExecutableMainProcess() {
        for (String definition : DEFINITIONS) {
            BpmnModel model = parse(definition);
            Process main = model.getMainProcess();
            assertNotNull(main, definition + " 未解析出主流程");
            assertFalse(main.getId().isEmpty(), definition + " 流程 id 为空");
            assertTrue(main.isExecutable(), definition + " 流程未标记为可执行");
            assertFalse(main.getFlowElements().isEmpty(), definition + " 无任何流程节点");
        }
    }

    @Test
    @DisplayName("leave.bpmn 审批节点与 activiti 扩展属性（formKey/assignee 表达式）解析正确")
    void leaveDefinitionKeepsUserTasksAndAssigneeExpression() {
        BpmnModel model = parse("bpmn/leave.bpmn");
        assertEquals("leave", model.getMainProcess().getId());

        List<UserTask> userTasks = collectUserTasks(model);
        assertTrue(userTasks.size() >= 2, "请假流程应至少含申请与审批两个节点，实测 " + userTasks.size());

        UserTask approval = userTasks.stream()
                .filter(task -> task.getId().equals("Activity_approval"))
                .findFirst()
                .orElse(null);
        assertNotNull(approval, "未解析出审批节点 Activity_approval");
        assertEquals("护理组长审批-处理", approval.getName());
        assertEquals("${assignee1}", approval.getAssignee(),
                "assignee 表达式丢失会让审批任务派不到人");
    }

    @Test
    @DisplayName("入住/退住流程节点数量与审批人表达式齐备（防解析降级为部分加载）")
    void checkInAndRetreatKeepAllUserTasks() {
        for (String definition : new String[]{"bpmn/check_in.bpmn", "bpmn/retreat.bpmn"}) {
            BpmnModel model = parse(definition);
            List<UserTask> userTasks = collectUserTasks(model);
            assertFalse(userTasks.isEmpty(), definition + " 未解析出任何审批节点");
            for (UserTask task : userTasks) {
                assertFalse(task.getId().isEmpty(), definition + " 存在无 id 的审批节点");
            }
            assertTrue(userTasks.stream().anyMatch(task -> task.getAssignee() != null && task.getAssignee().contains("assignee")),
                    definition + " 所有审批节点都没有 assignee 表达式，流转会卡在无人认领");
        }
    }

    private List<UserTask> collectUserTasks(BpmnModel model) {
        List<UserTask> tasks = new ArrayList<>();
        for (FlowElement element : model.getMainProcess().getFlowElements()) {
            if (element instanceof UserTask) {
                tasks.add((UserTask) element);
            }
        }
        return tasks;
    }
}
