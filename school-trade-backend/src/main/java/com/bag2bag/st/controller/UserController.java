package com.bag2bag.st.controller;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.bag2bag.st.entity.User;
import com.bag2bag.st.enums.ErrorMsg;
import com.bag2bag.st.service.UserService;
import com.bag2bag.st.service.EmailService;
import com.bag2bag.st.vo.R;
import com.bag2bag.st.vo.UserProfileVO;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;

import javax.annotation.Resource;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletResponse;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/**
 * 用户相关 控制层
 *
 * @author: ShanZhu
 * @date: 2024-01-05
 */
@CrossOrigin
@RestController
@RequestMapping("user")
public class UserController {

    @Resource
    private UserService userService;

    @Resource
    private EmailService emailService;

    @Value("${google.oauth2.client-id}")
    private String googleClientId;

    @Value("${google.oauth2.client-secret}")
    private String googleClientSecret;

    @Value("${google.oauth2.redirect-uri}")
    private String googleRedirectUri;

    @Value("${google.oauth2.token-uri}")
    private String googleTokenUri;

    @Value("${google.oauth2.token-info-uri}")
    private String googleTokenInfoUri;

    @Value("${google.oauth2.user-info-uri}")
    private String googleUserInfoUri;


    /**
     * 注册账号
     *
     * @param map 用户信息
     * @return 结果
     *
     */
    @PostMapping("sign-in")
    //public R signIn(@RequestBody User user) {
    public R signIn(@RequestBody Map<String, String> map) {
        User user = new User();
        user.setAccountNumber(map.get("accountNumber"));
        user.setUserPassword(map.get("userPassword"));
        user.setNickname(map.get("nickname"));

        String upi = map.get("upi");                 // 關鍵：拿到 UPI
        if (upi == null || upi.trim().isEmpty()) return R.fail(ErrorMsg.PARAM_ERROR);
        upi = upi.trim();
        user.setUPI(upi.trim());                     // 寫入到 User
        user.setEmailNumber(upi.trim() + "@aucklanduni.ac.nz");  // 你的需求：自動生成 Email


        String code = map.get("code");
        if (!emailService.verifyCode(user.getAccountNumber(), code)) {
            return R.fail(ErrorMsg.CODE_ERROR);
        }

        user.setSignInTime(new Timestamp(System.currentTimeMillis()));
        if (user.getAvatar() == null || "".equals(user.getAvatar())) {
            user.setAvatar("https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png");
        }
        if (userService.userSignIn(user)) {
            return R.success(user);
        }
        return R.fail(ErrorMsg.REGISTER_ERROR);
    }

    /**
     * 发送验证码
     *
     * @param upi 学生UPI
     * @return 结果
     */
    @GetMapping("code")
    public R sendCode(@RequestParam("upi") String upi) {
        try {
            emailService.sendCode(upi);
            return R.success();
        } catch (Exception e) {
            return R.fail(ErrorMsg.EMAIL_SEND_ERROR);
        }
    }

    /**
     * 登录
     *
     * @param UPI 账号
     * @param userPassword  密码
     * @return 登录结果
     */
    @PostMapping("google-login")
    public R googleLogin(@RequestBody Map<String, String> payload, HttpServletResponse response) {
        String code = payload.getOrDefault("code", "");
        if (code == null || code.trim().isEmpty()) {
            return R.fail(ErrorMsg.PARAM_ERROR);
        }
        String redirectUri = payload.getOrDefault("redirectUri", googleRedirectUri);
        if (redirectUri == null || redirectUri.trim().isEmpty()) {
            redirectUri = googleRedirectUri;
        }

        try {
            Map<String, Object> params = new HashMap<>();
            params.put("code", code.trim());
            params.put("client_id", googleClientId);
            params.put("client_secret", googleClientSecret);
            params.put("redirect_uri", redirectUri);
            params.put("grant_type", "authorization_code");

            String tokenResponse = HttpUtil.post(googleTokenUri, params);
            JSONObject tokenJson = JSON.parseObject(tokenResponse);
            if (tokenJson == null || tokenJson.containsKey("error")) {
                return R.fail(ErrorMsg.GOOGLE_AUTH_ERROR);
            }

            String idToken = tokenJson.getString("id_token");
            String accessToken = tokenJson.getString("access_token");
            if (idToken == null || idToken.trim().isEmpty()) {
                return R.fail(ErrorMsg.GOOGLE_AUTH_ERROR);
            }

            String tokenInfoResp = HttpUtil.get(googleTokenInfoUri + "?id_token=" + idToken);
            JSONObject tokenInfo = JSON.parseObject(tokenInfoResp);
            if (tokenInfo == null) {
                return R.fail(ErrorMsg.GOOGLE_AUTH_ERROR);
            }

            if (!googleClientId.equals(tokenInfo.getString("aud"))) {
                return R.fail(ErrorMsg.GOOGLE_AUTH_ERROR);
            }

            String email = tokenInfo.getString("email");
            if (email == null || email.trim().isEmpty()) {
                return R.fail(ErrorMsg.GOOGLE_AUTH_ERROR);
            }
            email = email.trim().toLowerCase(Locale.ROOT);
            if (!email.endsWith("@aucklanduni.ac.nz")) {
                return R.fail(ErrorMsg.INVALID_EMAIL_DOMAIN);
            }

            String emailVerified = tokenInfo.getString("email_verified");
            if (emailVerified != null && !"true".equalsIgnoreCase(emailVerified)) {
                return R.fail(ErrorMsg.GOOGLE_AUTH_ERROR);
            }

            String name = tokenInfo.getString("name");
            String picture = tokenInfo.getString("picture");

            if ((name == null || name.trim().isEmpty()) || (picture == null || picture.trim().isEmpty())) {
                if (accessToken != null && !accessToken.trim().isEmpty()) {
                    String userInfoResp = HttpUtil.get(googleUserInfoUri + "?access_token=" + accessToken);
                    JSONObject userInfo = JSON.parseObject(userInfoResp);
                    if (userInfo != null) {
                        if (name == null || name.trim().isEmpty()) {
                            name = userInfo.getString("name");
                        }
                        if (picture == null || picture.trim().isEmpty()) {
                            picture = userInfo.getString("picture");
                        }
                    }
                }
            }

            if (name == null || name.trim().isEmpty()) {
                int index = email.indexOf('@');
                name = index > 0 ? email.substring(0, index) : email;
            }
            String upi = email;
            if (picture == null || picture.trim().isEmpty()) {
                picture = "https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png";
            }

            User user = userService.findByEmail(email);
            if (user == null) {
                user = new User();
                user.setEmailNumber(email);
                user.setAccountNumber(upi);
                user.setUPI(upi);
                user.setNickname(name);
                user.setAvatar(picture);
                user.setUserPassword(null);
                user.setSignInTime(new Timestamp(System.currentTimeMillis()));
                if (!userService.userSignIn(user)) {
                    return R.fail(ErrorMsg.SYSTEM_ERROR);
                }
                user = userService.findByEmail(email);
            } else {
                if (user.getUserStatus() != null && user.getUserStatus().equals((byte) 1)) {
                    return R.fail(ErrorMsg.ACCOUNT_Ban);
                }

                User patch = new User();
                patch.setId(user.getId());
                boolean needUpdate = false;
                if (!upi.equals(user.getAccountNumber())) {
                    patch.setAccountNumber(upi);
                    needUpdate = true;
                }
                if (!upi.equals(user.getUPI())) {
                    patch.setUPI(upi);
                    needUpdate = true;
                }
                if (user.getEmailNumber() == null || !user.getEmailNumber().equalsIgnoreCase(email)) {
                    patch.setEmailNumber(email);
                    needUpdate = true;
                }
                if (name != null && !name.equals(user.getNickname())) {
                    patch.setNickname(name);
                    needUpdate = true;
                }
                if (picture != null && !picture.equals(user.getAvatar())) {
                    patch.setAvatar(picture);
                    needUpdate = true;
                }
                if (needUpdate) {
                    userService.updateUserSelective(patch);
                    user = userService.getUser(user.getId());
                }
            }

            if (user == null) {
                return R.fail(ErrorMsg.SYSTEM_ERROR);
            }

            if (user.getUserStatus() != null && user.getUserStatus().equals((byte) 1)) {
                return R.fail(ErrorMsg.ACCOUNT_Ban);
            }

            Cookie cookie = new Cookie("shUserId", String.valueOf(user.getId()));
            cookie.setPath("/");
            cookie.setHttpOnly(false);
            response.addCookie(cookie);

            return R.success(UserProfileVO.from(user));
        } catch (Exception e) {
            e.printStackTrace();
            return R.fail(ErrorMsg.GOOGLE_AUTH_ERROR);
        }
    }



    /**
     * 登录
     *
     * @param UPI 账号
     * @param userPassword  密码
     * @return 登录结果
     */
    @RequestMapping("login")
    public R login(
            @RequestParam("UPI") @NotEmpty @NotNull String UPI,
            @RequestParam("userPassword") @NotEmpty @NotNull String userPassword,
            HttpServletResponse response
    ) {
        User user = userService.userLogin(UPI, userPassword);
        if (null == user) {
            return R.fail(ErrorMsg.EMAIL_LOGIN_ERROR);
        }
        if (user.getUserStatus() != null && user.getUserStatus().equals((byte) 1)) {
            return R.fail(ErrorMsg.ACCOUNT_Ban);
        }

        Cookie cookie = new Cookie("shUserId", String.valueOf(user.getId()));
        cookie.setPath("/");
        cookie.setHttpOnly(false);
        response.addCookie(cookie);
        return R.success(UserProfileVO.from(user));
    }

    /**
     * 退出登录
     *
     * @param shUserId 用户id
     * @return 结果
     */
    @RequestMapping("logout")
    public R logout(
            @CookieValue(value = "shUserId", defaultValue = "") String shUserId, HttpServletResponse response
    ) {
        if (shUserId.isEmpty()) {
            return R.fail(ErrorMsg.COOKIE_ERROR);
        }
        Cookie cookie = new Cookie("shUserId", shUserId);
        cookie.setMaxAge(0);
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
        return R.success();
    }

    /**
     * 获取用户信息
     *
     * @param id 用户ID
     * @return 用户信息
     */
    @GetMapping("info")
    public R getOneUser(
            @CookieValue(value = "shUserId", defaultValue = "") String id
    ) {
        if (id.isEmpty()) {
            return R.fail(ErrorMsg.COOKIE_ERROR);
        }
        return R.success(userService.getUser(Long.valueOf(id)));
    }

    @GetMapping("{id}")
    public R getPublicUserById(@PathVariable("id") Long id) {
        User user = userService.getUser(id);   // 已存在的 Service 方法
        if (user == null) {
            return R.fail(ErrorMsg.SYSTEM_ERROR); // 沒這個人時回 404/自定錯誤
        }

        Map<String, Object> data = new HashMap<>();
        data.put("id", user.getId());
        data.put("nickname", user.getNickname());
        data.put("avatar", user.getAvatar());
        data.put("country", user.getCountry());   // ← 確認實體有這些 getter
        data.put("major", user.getMajor());
        data.put("degree", user.getDegree());
        data.put("signInTime", user.getSignInTime());

        return R.success(data);
    }

    /**
     * 修改用户公开信息
     *
     * @param id   用户id
     * @param user 用户信息
     * @return 修改结果
     */
    @PostMapping("/info")
    public R updateUserPublicInfo(@CookieValue(value = "shUserId", defaultValue = "") String id, @RequestBody User user) {
        if (id.isEmpty()) {
            return R.fail(ErrorMsg.COOKIE_ERROR);
        }
        user.setId(Long.valueOf(id));

        if (userService.updateUserInfo(user)) {
            return R.success();
        }
        return R.fail(ErrorMsg.SYSTEM_ERROR);
    }


    /**
     * 修改密码
     *
     * @param id          用户id
     * @param oldPassword 旧密码
     * @param newPassword 新密码
     * @return
     */
    @GetMapping("/password")
    public R updateUserPassword(
            @CookieValue(value = "shUserId", defaultValue = "") String id,
            @RequestParam("oldPassword") @NotEmpty @NotNull String oldPassword,
            @RequestParam("newPassword") @NotEmpty @NotNull String newPassword) {
        if (id.isEmpty()) {
            return R.fail(ErrorMsg.COOKIE_ERROR);
        }
        if (userService.updatePassword(newPassword, oldPassword, Long.valueOf(id))
        ) {
            return R.success();
        }
        return R.fail(ErrorMsg.PASSWORD_RESET_ERROR);
    }
}
