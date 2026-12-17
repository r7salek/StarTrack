package com.star_track.star_track.starTrack.registration.controller;

import com.star_track.star_track.starTrack.registration.config.CurrentUser;
import com.star_track.star_track.starTrack.registration.dto.LocalUser;
import com.star_track.star_track.starTrack.registration.dto.UserInfo;
import com.star_track.star_track.starTrack.registration.util.GeneralUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SessionController {
    public record Session(String mode, UserInfo user, String csrfToken) {}

    @Value("${startrack.cambridge.enabled:false}")
    private boolean cambridge;

    @GetMapping("/api/session")
    public Session session(@CurrentUser LocalUser user, HttpServletRequest request) {
        if (!cambridge) return new Session("local", null, null);
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return new Session("cambridge", user == null ? null : GeneralUtils.buildUserInfo(user), token.getToken());
    }
}
