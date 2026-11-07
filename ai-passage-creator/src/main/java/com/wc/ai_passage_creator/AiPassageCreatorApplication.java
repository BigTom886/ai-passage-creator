package com.wc.ai_passage_creator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

@SpringBootApplication
@EnableAspectJAutoProxy(exposeProxy = true) // 开启AspectJ代理，并暴露代理对象
public class AiPassageCreatorApplication {

	public static void main(String[] args) {
		SpringApplication.run(AiPassageCreatorApplication.class, args);
	}

}
