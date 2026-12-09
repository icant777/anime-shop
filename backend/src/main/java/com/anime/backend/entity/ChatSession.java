package com.anime.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 买家↔卖家聊天会话 */
@Data
@TableName("chat_session")
public class ChatSession {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("buyer_id")
    private Long buyerId;
    @TableField("seller_id")
    private Long sellerId;
    @TableField("merchant_id")
    private Long merchantId;
    @TableField("goods_id")
    private Long goodsId;
    @TableField("last_message")
    private String lastMessage;
    @TableField("last_time")
    private LocalDateTime lastTime;
    private Integer status;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    /** 前端展示用：对方用户名 / 商品名（不映射表字段） */
    @TableField(exist = false)
    private String peerName;
    @TableField(exist = false)
    private String goodsName;
}
