package com.bag2bag.st.service;

import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.bag2bag.st.entity.User;
import com.bag2bag.st.enums.ErrorMsg;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class GoogleOAuthService {

    @Resource
    private UserService userService;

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

    public User authenticate(String code, String redirectUri) {
        if (code == null || code.trim().isEmpty()) {
            throw new GoogleOAuthException(ErrorMsg.PARAM_ERROR);
        }
        String finalRedirectUri = redirectUri;
        if (finalRedirectUri == null || finalRedirectUri.trim().isEmpty()) {
            finalRedirectUri = googleRedirectUri;
        }

        try {
            Map<String, Object> params = new HashMap<>();
            params.put("code", code.trim());
            params.put("client_id", googleClientId);
            params.put("client_secret", googleClientSecret);
            params.put("redirect_uri", finalRedirectUri);
            params.put("grant_type", "authorization_code");

            String tokenResponse = HttpUtil.post(googleTokenUri, params);
            JSONObject tokenJson = JSON.parseObject(tokenResponse);
            if (tokenJson == null || tokenJson.containsKey("error")) {
                throw new GoogleOAuthException(ErrorMsg.GOOGLE_AUTH_ERROR);
            }

            String idToken = tokenJson.getString("id_token");
            String accessToken = tokenJson.getString("access_token");
            if (idToken == null || idToken.trim().isEmpty()) {
                throw new GoogleOAuthException(ErrorMsg.GOOGLE_AUTH_ERROR);
            }

            String tokenInfoResp = HttpUtil.get(googleTokenInfoUri + "?id_token=" + idToken);
            JSONObject tokenInfo = JSON.parseObject(tokenInfoResp);
            if (tokenInfo == null) {
                throw new GoogleOAuthException(ErrorMsg.GOOGLE_AUTH_ERROR);
            }

            if (!googleClientId.equals(tokenInfo.getString("aud"))) {
                throw new GoogleOAuthException(ErrorMsg.GOOGLE_AUTH_ERROR);
            }

            String email = tokenInfo.getString("email");
            if (email == null || email.trim().isEmpty()) {
                throw new GoogleOAuthException(ErrorMsg.GOOGLE_AUTH_ERROR);
            }
            email = email.trim().toLowerCase(Locale.ROOT);
            if (!email.endsWith("@aucklanduni.ac.nz")) {
                throw new GoogleOAuthException(ErrorMsg.INVALID_EMAIL_DOMAIN);
            }

            String emailVerified = tokenInfo.getString("email_verified");
            if (emailVerified != null && !"true".equalsIgnoreCase(emailVerified)) {
                throw new GoogleOAuthException(ErrorMsg.GOOGLE_AUTH_ERROR);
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
                    throw new GoogleOAuthException(ErrorMsg.SYSTEM_ERROR);
                }
                user = userService.findByEmail(email);
            } else {
                if (user.getUserStatus() != null && user.getUserStatus().equals((byte) 1)) {
                    throw new GoogleOAuthException(ErrorMsg.ACCOUNT_Ban);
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
                throw new GoogleOAuthException(ErrorMsg.SYSTEM_ERROR);
            }

            if (user.getUserStatus() != null && user.getUserStatus().equals((byte) 1)) {
                throw new GoogleOAuthException(ErrorMsg.ACCOUNT_Ban);
            }

            return user;
        } catch (GoogleOAuthException e) {
            throw e;
        } catch (Exception e) {
            throw new GoogleOAuthException(ErrorMsg.GOOGLE_AUTH_ERROR, e);
        }
    }

    public static class GoogleOAuthException extends RuntimeException {
        private final ErrorMsg errorMsg;

        public GoogleOAuthException(ErrorMsg errorMsg) {
            super(errorMsg.getMsg());
            this.errorMsg = errorMsg;
        }

        public GoogleOAuthException(ErrorMsg errorMsg, Throwable cause) {
            super(errorMsg.getMsg(), cause);
            this.errorMsg = errorMsg;
        }

        public ErrorMsg getErrorMsg() {
            return errorMsg;
        }
    }
}