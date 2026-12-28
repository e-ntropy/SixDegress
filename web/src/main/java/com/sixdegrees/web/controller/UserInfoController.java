package com.sixdegrees.web.controller;

import com.sixdegrees.sdk.dto.UserLoginDto;
import com.sixdegrees.sdk.request.LoginRequest;
import com.sixdegrees.sdk.request.UserInfoRequest;
import com.sixdegrees.sdk.response.UserInfoResponse;
import com.sixdegrees.sdk.result.Result;
import com.sixdegrees.sdk.service.UserInfoService;
import com.sixdegrees.sdk.service.UserLoginService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import java.io.IOException;
import java.security.Principal;

@RestController
@RequestMapping("/api/user-info")
@RequiredArgsConstructor
public class UserInfoController {

    private final UserInfoService userInfoService;
    private final UserLoginService userLoginService;

    @GetMapping("/getUserInfo")
    public Result<UserInfoResponse> getUserInfo(
            @RequestParam("userId") Long userId,
            Principal principal
    ) {
        return Result.success(userInfoService.getUserInfo(principal.getName(), userId));
    }

    @PostMapping("/changeLoginPassword")
    public Result<UserLoginDto> changeLoginPassword(
            @Valid @RequestBody LoginRequest request,
            Principal principal
    ) {
        return Result.success(userLoginService.changePassword(
                principal.getName(),
                request.getUserId(),
                request.getPassword()
        ));
    }

    @PostMapping("/editUserInfo")
    public Result<UserInfoResponse> editUserInfo(
            @Valid @RequestBody UserInfoRequest request,
            Principal principal
    ) {
        return Result.success(userInfoService.editUserInfo(principal.getName(), request));
    }

    @PostMapping(value = "/editUserProfile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<UserInfoResponse> editUserProfile(
            @RequestParam("image") MultipartFile image,
            @RequestParam("userId") Long userId,
            Principal principal
    ) {
        if (image.getSize() > 5L * 1024 * 1024) {
            throw new IllegalArgumentException("图片文件大小不能超过 5MB");
        }
        try {
            return Result.success(userInfoService.editUserProfile(
                    principal.getName(),
                    userId,
                    image.getBytes(),
                    image.getContentType()
            ));
        } catch (IOException exception) {
            throw new IllegalStateException("读取上传图片失败", exception);
        }
    }
}
