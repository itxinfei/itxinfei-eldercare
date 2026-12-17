package com.itxinfei.eldercare.service.test;

import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.Deployment;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * @author itxinfei-eldercare
 */
@SpringBootTest
public class ActivitiDeploymentTest {
private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ActivitiDeploymentTest.class);

    @Autowired
    private RepositoryService repositoryService;

    @Test
    public void testDeploymentByCheckIn(){

        String fileName = "bpmn/check_in.bpmn";
        //定义流程
        Deployment deployment = repositoryService.createDeployment()
                .addClasspathResource(fileName)
                .name("checkIn")
                .deploy();
        //部署流程
        log.info("{}", deployment.getId());
        log.info("{}", deployment.getName());
    }

    @Test
    public void testDeploymentByRetreat(){

        String fileName = "bpmn/retreat.bpmn";
        //定义流程
        Deployment deployment = repositoryService.createDeployment()
                .addClasspathResource(fileName)
                .name("retreat")
                .deploy();
        //部署流程
        log.info("{}", deployment.getId());
        log.info("{}", deployment.getName());
    }

    @Test
    public void testDeploymentByLeave(){

        String fileName = "bpmn/leave.bpmn";
        //定义流程
        Deployment deployment = repositoryService.createDeployment()
                .addClasspathResource(fileName)
                .name("leave")
                .deploy();
        //部署流程
        log.info("{}", deployment.getId());
        log.info("{}", deployment.getName());
    }
}
