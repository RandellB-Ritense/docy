package com.ritense.docy.agentcore

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["com.ritense.docy"])
class AgentCoreApplication

fun main(args: Array<String>) {
    runApplication<AgentCoreApplication>(*args)
}
