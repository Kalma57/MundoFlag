package com.example.flagdemo.BusinessLayer.BorderHopBL;

import com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizDevConfig;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.time.LocalDate;

/**
 * Marks that this browser already started today's Border Hop, with a cookie holding the date -
 * the same convenience gate as the Daily Quiz's (see DailyQuizPlayedGuardBL): not anti-cheat,
 * just "once a day" for normal play. Set on the first guess, so opening the page to look at
 * the day's two countries does not use up the day. Bypassed in the Daily Quiz's dev mode.
 */
public final class BorderHopPlayedGuardBL {

    private static final String COOKIE_NAME = "borderHopPlayed";

    private BorderHopPlayedGuardBL() {}

    public static boolean hasPlayed(HttpServletRequest request, LocalDate date) {
        if (DailyQuizDevConfig.DEV_MODE_ENABLED) return false;
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return false;
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName()) && date.toString().equals(cookie.getValue())) return true;
        }
        return false;
    }

    public static void markPlayed(HttpServletResponse response, LocalDate date) {
        Cookie cookie = new Cookie(COOKIE_NAME, date.toString());
        cookie.setMaxAge(60 * 60 * 30);
        cookie.setPath("/");
        response.addCookie(cookie);
    }
}
