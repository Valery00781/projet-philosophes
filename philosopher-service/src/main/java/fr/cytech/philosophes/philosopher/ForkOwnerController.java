package fr.cytech.philosophes.philosopher;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class ForkOwnerController {
    private final DistributedForks forks;
    public ForkOwnerController(DistributedForks forks) { this.forks = forks; }

    @GetMapping("/fork")
    public Map<String, Object> fork() { return forks.ownedForkState(); }
}