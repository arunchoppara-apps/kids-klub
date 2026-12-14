package com.kidsklub.job.web;

import com.kidsklub.job.api.JobApi;
import com.kidsklub.job.api.JobQueryApi;
import com.kidsklub.job.domain.JobStatus;
import com.kidsklub.job.domain.JobStepType;
import com.kidsklub.job.domain.JobType;
import com.kidsklub.security.web.SecurityCurrentUser;
import com.kidsklub.shared.exception.ConflictException;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/jobs")
public class JobController {

    private final JobQueryApi jobQuery;
    private final JobApi jobApi;

    public JobController(JobQueryApi jobQuery, JobApi jobApi) {
        this.jobQuery = jobQuery;
        this.jobApi = jobApi;
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER','VIEWER')")
    @GetMapping
    public String list(
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) JobType type,
            @RequestParam(defaultValue = "0") int page,
            Model model) {
        model.addAttribute("pageTitle", "Jobs");
        model.addAttribute(
                "jobs",
                jobQuery.listJobs(
                        status,
                        type,
                        PageRequest.of(page, 20, Sort.by(Sort.Direction.DESC, "createdAt"))));
        model.addAttribute("statuses", JobStatus.values());
        model.addAttribute("types", JobType.values());
        model.addAttribute("filterStatus", status);
        model.addAttribute("filterType", type);
        return "job/list";
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER','VIEWER')")
    @GetMapping("/{publicId}")
    public String detail(@PathVariable UUID publicId, Model model) {
        model.addAttribute("pageTitle", "Job");
        model.addAttribute("job", jobQuery.status(publicId));
        return "job/detail";
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER','VIEWER')")
    @GetMapping(value = "/{publicId}/progress", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Object progress(@PathVariable UUID publicId) {
        return jobQuery.progress(publicId);
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @PostMapping("/{publicId}/retry")
    public String retry(
            @PathVariable UUID publicId,
            @RequestParam(required = false) JobStepType fromStep,
            RedirectAttributes flash) {
        try {
            jobApi.retry(publicId, fromStep);
            flash.addFlashAttribute("toastSuccess", "Retry queued");
        } catch (ConflictException | IllegalArgumentException ex) {
            flash.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/jobs/" + publicId;
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @PostMapping("/{publicId}/cancel")
    public String cancel(@PathVariable UUID publicId, RedirectAttributes flash) {
        jobApi.cancel(publicId);
        flash.addFlashAttribute("toastSuccess", "Cancellation requested");
        return "redirect:/jobs/" + publicId;
    }
}