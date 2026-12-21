package com.jnu.sam.app;

/**
 * 程序入口。
 *
 * <p>启动后自动执行端到端演示：登录鉴权、节点注册、指标上报、日志基线、
 * 篡改检测、攻击源阻断、哈希链校验与报表导出。</p>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        ApplicationContext context = ApplicationContext.bootstrap();
        new DemoScenario(context).run();
    }
}
