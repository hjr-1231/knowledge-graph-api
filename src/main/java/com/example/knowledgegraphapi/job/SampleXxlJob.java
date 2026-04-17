package com.example.knowledgegraphapi.job;

import com.xxl.job.core.handler.annotation.XxlJob;
import org.springframework.stereotype.Component;

/**
 * 示例xxl-job任务
 */
@Component
public class SampleXxlJob {

    /**
     * 示例任务
     */
    @XxlJob("sampleJobHandler")
    public void sampleJobHandler() throws Exception {
        System.out.println("XXL-Job 示例任务执行中...");
        // 在这里编写具体的任务逻辑
        // 例如：数据同步、定时计算、邮件发送等
        System.out.println("XXL-Job 示例任务执行完成");
    }
}