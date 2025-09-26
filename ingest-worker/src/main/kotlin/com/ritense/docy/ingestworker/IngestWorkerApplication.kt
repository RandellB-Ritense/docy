package com.ritense.docy.ingestworker

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class IngestWorkerApplication

fun main(args: Array<String>) {
    runApplication<IngestWorkerApplication>(*args)
}
