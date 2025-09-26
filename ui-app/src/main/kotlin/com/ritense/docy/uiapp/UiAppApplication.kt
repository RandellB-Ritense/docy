package com.ritense.docy.uiapp

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["com.ritense.docy"])
class UiApplication

fun main(args: Array<String>) {
    runApplication<UiApplication>(*args)
}

