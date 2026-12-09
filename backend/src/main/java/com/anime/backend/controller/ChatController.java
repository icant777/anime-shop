package com.anime.backend.controller;

import com.anime.backend.common.Result;
import com.anime.backend.service.ChatService;
import com.anime.backend.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 聊天接口：买家↔卖家。需登录。 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService service;
    private final AuthUtil auth;

    /** 联系卖家：传入商品id，商品要能查到对应的商家登录账号 */
    @PostMapping("/open")
    public Result<?> open(@RequestBody Map<String, Object> body) {
        Long buyer = auth.requireUserId();
        Long goodsId = body.get("goodsId") == null ? null : Long.valueOf(body.get("goodsId").toString());
        return Result.ok(service.openSession(buyer, service.sellerOfGoods(goodsId), goodsId));
    }

    @GetMapping("/sessions")
    public Result<?> sessions() { return Result.ok(service.mySessions(auth.requireUserId())); }

    @GetMapping("/messages/{sessionId}")
    public Result<?> messages(@PathVariable Long sessionId) { return Result.ok(service.messages(auth.requireUserId(), sessionId)); }

    @PostMapping("/send")
    public Result<?> send(@RequestBody Map<String, Object> body) {
        Long uid = auth.requireUserId();
        Long sessionId = body.get("sessionId") == null ? null : Long.valueOf(body.get("sessionId").toString());
        return Result.ok(service.send(uid, sessionId, String.valueOf(body.get("content"))));
    }

    @GetMapping("/unread")
    public Result<?> unread() { return Result.ok(service.unread(auth.requireUserId())); }
}
