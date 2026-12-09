package com.anime.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 聊天消息 */
@Data
@TableName("chat_message")
public class ChatMessage {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("session_id")
    private Long sessionId;
    @TableField("sender_id")
    private Long senderId;
    @TableField("sender_role")
    private Integer senderRole;
    private String content;
    @TableField("is_read")
    private Integer isRead;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
