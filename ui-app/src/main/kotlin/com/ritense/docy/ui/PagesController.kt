package com.ritense.docy.ui

import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam

@Controller
class PagesController(private val agent: AgentCoreClient) {

    @GetMapping("/")
    fun index(model: Model): String {
        model.addAttribute("projects", listOf("orders-app", "billing-app")) // placeholder
        return "index"
    }

    @PostMapping("/ask")
    fun ask(@RequestParam projectId: String,
            @RequestParam question: String,
            model: Model): String {
        val response = agent.ask(projectId, question)
        model.addAttribute("response", response)
        return "fragments/answer :: answer"
    }
}