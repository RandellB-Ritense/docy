package com.ritense.docy.ingestworker

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["com.ritense.docy"])
class IngestWorkerApplication

fun main(args: Array<String>) {
    runApplication<IngestWorkerApplication>(*args)
}
