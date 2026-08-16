package com.re.session3_lesson4.controller;



import com.re.session3_lesson4.entity.Candidate;
import com.re.session3_lesson4.service.CandidateETLService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/candidates")
public class CandidateController {

    private final CandidateETLService candidateETLService;

    public CandidateController(CandidateETLService candidateETLService) {
        this.candidateETLService = candidateETLService;
    }

    @PostMapping("/parse")
    public Candidate parseResume(@RequestBody String resumeText) {
        return candidateETLService.processResume(resumeText);
    }
}