/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 60-01
 * 课名：迷你 IOC 容器（反射装配）
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用自定义 @Component/@Inject 注解 + 反射扫描类、实例化 Bean、按类型注入字段，完成一个能创建对象并注入依赖的迷你容器；找不到依赖时抛出带具体类名与字段名的异常。
 *   - 【考核点】运行时注解、反射创建对象、字段注入、异常信息设计
 *   - 【易错点】只扫描 public 字段；注入顺序依赖手写；找不到依赖时抛 NullPointerException
 *   - 【提示】先注册所有 Bean，再统一做第二轮注入；字段注入要 setAccessible(true)；缺依赖抛 IllegalStateException 并写清类名与字段名
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@interface EntComponent {
}

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
@interface EntInject {
}

@EntComponent
class EntMiniRepo {
    String findName(int id) {
        return "user-" + id;
    }
}

@EntComponent
class EntMiniService {
    @EntInject
    EntMiniRepo repo;

    String hello(int id) {
        return "hello " + repo.findName(id);
    }
}

public class SpringIocMiniContainer {
    static final Map<String, Object> CONTAINER = new LinkedHashMap<>();

    static void scan(Class<?>... types) throws Exception {
        for (Class<?> type : types) {
            if (!type.isAnnotationPresent(EntComponent.class)) {
                continue;
            }
            CONTAINER.put(type.getSimpleName(), type.getDeclaredConstructor().newInstance());
        }
        for (Object bean : CONTAINER.values()) {
            for (Field field : bean.getClass().getDeclaredFields()) {
                if (!field.isAnnotationPresent(EntInject.class)) {
                    continue;
                }
                Object dependency = CONTAINER.get(field.getType().getSimpleName());
                if (dependency == null) {
                    throw new IllegalStateException("找不到依赖：" + field.getType().getSimpleName()
                            + "，注入位置 " + bean.getClass().getSimpleName() + "." + field.getName());
                }
                field.setAccessible(true);
                field.set(bean, dependency);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        scan(EntMiniRepo.class, EntMiniService.class);
        System.out.println("容器内 Bean：" + CONTAINER.keySet());
        EntMiniService service = (EntMiniService) CONTAINER.get("EntMiniService");
        System.out.println("注入后调用：" + service.hello(7));
        System.out.println("容器规则：Bean 默认单例；第二轮统一注入；缺依赖必须报出具体类与字段");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给容器加单例校验：同一个类重复注册时抛出异常，并写一段验证代码。
 * 2. 支持按接口类型注入（一个接口多个实现时报错并列出候选），说明为什么“按类型”比“按名字”更安全。
 * 3. 挑战：把字段注入改为构造器注入，比较两种方式在“依赖缺失暴露时机”和“可测试性”上的差异。
 * ============================================================
 */
