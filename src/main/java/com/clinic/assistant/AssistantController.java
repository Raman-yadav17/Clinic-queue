package com.clinic.assistant;

import com.clinic.model.AppUser;
import com.clinic.web.AuthInterceptor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Under /api/patient, so AuthInterceptor allows logged-in patients only. */
@RestController
@RequestMapping("/api/patient/assistant")
public class AssistantController {

    public record ChatRequest(List<AssistantService.Message> messages) {}

    private final AssistantService assistant;

    public AssistantController(AssistantService assistant) {
        this.assistant = assistant;
    }

    @PostMapping
    public AssistantService.Reply chat(@RequestAttribute(AuthInterceptor.USER_ATTR) AppUser me,
                                       @RequestBody ChatRequest req) {
        return assistant.chat(me.getId(), req.messages());
    }
}
