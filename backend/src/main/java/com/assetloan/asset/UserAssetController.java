package com.assetloan.asset;

import com.assetloan.asset.dto.AvailableAssetResponse;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user/assets")
@PreAuthorize("hasRole('USER')")
public class UserAssetController {

    private final AssetService assetService;

    public UserAssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping
    public List<AvailableAssetResponse> listAvailable() {
        return assetService.listAvailableForUser();
    }
}
