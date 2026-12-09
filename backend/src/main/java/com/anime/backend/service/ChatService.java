package com.anime.backend.service;

import com.anime.backend.common.BizException;
import com.anime.backend.entity.*;
import com.anime.backend.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 聊天服务：买家↔卖家会话与消息。
 * 会话按 (买家, 卖家, 商品) 唯一，重复咨询同一商品会复用同一会话。
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final UserMapper userMapper;
    private final GoodsMapper goodsMapper;
    private final MerchantMapper merchantMapper;

    /**
     * 发起/获取会话。买家点"联系卖家"时调用。
     * @param buyerId 当前买家
     * @param sellerUserId 卖家登录账号id（商品的 owner_user_id）
     * @param goodsId 咨询的商品id
     */
    @Transactional(rollbackFor = Exception.class)
    public ChatSession openSession(Long buyerId, Long sellerUserId, Long goodsId) {
        if (sellerUserId == null) throw new BizException("该商品暂不支持咨询");
        if (buyerId.equals(sellerUserId)) throw new BizException("不能和自己聊天");
        ChatSession s = sessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getBuyerId, buyerId)
                .eq(ChatSession::getSellerId, sellerUserId)
                .eq(ChatSession::getGoodsId, goodsId));
        if (s == null) {
            s = new ChatSession();
            s.setBuyerId(buyerId);
            s.setSellerId(sellerUserId);
            s.setGoodsId(goodsId);
            s.setStatus(1);
            Merchant m = merchantMapper.selectOne(new LambdaQueryWrapper<Merchant>().eq(Merchant::getOwnerUserId, sellerUserId));
            s.setMerchantId(m == null ? null : m.getId());
            sessionMapper.insert(s);
        }
        return s;
    }

    /** 我的会话列表（买家看自己发起的，卖家看别人发给自己的） */
    public List<Map<String, Object>> mySessions(Long userId) {
        List<ChatSession> list = sessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getBuyerId, userId)
                .or().eq(ChatSession::getSellerId, userId)
                .orderByDesc(ChatSession::getLastTime));
        List<Map<String, Object>> out = new ArrayList<>();
        for (ChatSession s : list) {
            Map<String, Object> m = new HashMap<>();
            m.put("session", s);
            // 对方 = 如果我是买家，对方是卖家；反之亦然
            Long peerId = userId.equals(s.getBuyerId()) ? s.getSellerId() : s.getBuyerId();
            User peer = userMapper.selectById(peerId);
            m.put("peerName", peer == null ? "未知用户" : peer.getUsername());
            if (s.getGoodsId() != null) {
                Goods g = goodsMapper.selectById(s.getGoodsId());
                m.put("goodsName", g == null ? null : g.getGoodsName());
            }
            out.add(m);
        }
        return out;
    }

    /** 发消息：自动判定发送者角色，更新会话的最后消息 */
    @Transactional(rollbackFor = Exception.class)
    public ChatMessage send(Long userId, Long sessionId, String content) {
        if (content == null || content.isBlank()) throw new BizException("消息不能为空");
        if (content.length() > 500) throw new BizException("消息不能超过500字");
        ChatSession s = sessionMapper.selectById(sessionId);
        if (s == null) throw new BizException("会话不存在");
        if (!userId.equals(s.getBuyerId()) && !userId.equals(s.getSellerId())) {
            throw new BizException("无权在此会话发言");
        }
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(sessionId);
        msg.setSenderId(userId);
        msg.setSenderRole(userId.equals(s.getBuyerId()) ? 1 : 2);
        msg.setContent(content);
        msg.setIsRead(0);
        messageMapper.insert(msg);

        s.setLastMessage(content);
        s.setLastTime(LocalDateTime.now());
        sessionMapper.updateById(s);
        return msg;
    }

    /** 会话消息列表（进入聊天页时拉），并把对方发的消息标为已读 */
    @Transactional(rollbackFor = Exception.class)
    public List<ChatMessage> messages(Long userId, Long sessionId) {
        ChatSession s = sessionMapper.selectById(sessionId);
        if (s == null) throw new BizException("会话不存在");
        if (!userId.equals(s.getBuyerId()) && !userId.equals(s.getSellerId())) {
            throw new BizException("无权查看此会话");
        }
        // 把对方发给我的消息标记为已读
        Long peerId = userId.equals(s.getBuyerId()) ? s.getSellerId() : s.getBuyerId();
        messageMapper.update(null, new LambdaUpdateWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .eq(ChatMessage::getSenderId, peerId)
                .eq(ChatMessage::getIsRead, 0)
                .set(ChatMessage::getIsRead, 1));
        return messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .orderByAsc(ChatMessage::getId));
    }

    /** 按商品找到对应的卖家登录账号id（merchant.owner_user_id） */
    public Long sellerOfGoods(Long goodsId) {
        if (goodsId == null) return null;
        Goods g = goodsMapper.selectById(goodsId);
        if (g == null || g.getMerchantId() == null) return null;
        Merchant m = merchantMapper.selectById(g.getMerchantId());
        return m == null ? null : m.getOwnerUserId();
    }

    /** 未读消息数（卖家顶部角标用） */
    public Map<String, Object> unread(Long userId) {
        Long count = messageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getIsRead, 0)
                .inSql(ChatMessage::getSessionId,
                        "select id from chat_session where buyer_id=" + userId + " or seller_id=" + userId)
                .ne(ChatMessage::getSenderId, userId));
        return Map.of("unread", count == null ? 0 : count);
    }
}
