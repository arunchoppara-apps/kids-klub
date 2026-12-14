package com.kidsklub.video.web;

import com.kidsklub.security.web.SecurityCurrentUser;
import com.kidsklub.shared.exception.ConflictException;
import com.kidsklub.video.domain.VideoFormat;
import com.kidsklub.video.service.VideoProductionService;
import com.kidsklub.video.service.VideoProjectService;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/topics")
public class TopicVideoController {

    private final VideoProductionService productionService;

    public TopicVideoController(VideoProductionService productionService) {
        this.productionService = productionService;
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")
    @PostMapping("/{publicId}/create-video")
    public String createVideo(
            @PathVariable UUID publicId,
            @RequestParam VideoFormat format,
            @RequestParam(required = false) UUID templateId,
            @RequestParam(required = false) UUID voiceId,
            RedirectAttributes flash) {
        try {
            var job = productionService.startFromTopic(
                    new VideoProjectService.CreateProjectCommand(publicId, format, templateId, voiceId, null),
                    SecurityCurrentUser.username());
            flash.addFlashAttribute("toastSuccess", "Production job created");
            return "redirect:/jobs/" + job.publicId();
        } catch (ConflictException ex) {
            flash.addFlashAttribute("toastError", ex.getMessage());
            return "redirect:/topics/" + publicId;
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("toastError", ex.getMessage());
            return "redirect:/topics/" + publicId;
        }
    }
}