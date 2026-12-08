package com.pulse.web;

import com.pulse.dto.TaskDtos.SubmitTaskRequest;
import com.pulse.dto.TaskDtos.TaskResponse;
import com.pulse.service.TaskService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @GetMapping
    public List<TaskResponse> list() {
        return taskService.list();
    }

    @GetMapping("/{id}")
    public TaskResponse get(@PathVariable String id) {
        return taskService.get(id);
    }

    @PostMapping
    public TaskResponse submit(@Valid @RequestBody SubmitTaskRequest req) {
        return taskService.submit(req);
    }

    @PostMapping("/{id}/stop")
    public TaskResponse stop(@PathVariable String id) {
        return taskService.stop(id);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        taskService.delete(id);
    }

    @GetMapping(value = "/{id}/logs", produces = "text/plain;charset=UTF-8")
    public String logs(@PathVariable String id, @RequestParam(defaultValue = "0") int tail) {
        return taskService.logs(id, tail);
    }
}
