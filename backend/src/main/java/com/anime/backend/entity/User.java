package com.anime.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("user")//这个类对应数据库里的user表，@tableName.@tableField就是在告诉mybatis"这个属性对应哪一列“，这就是映射-表和对象一一对应
public class User {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;//对应表的username列
    private String phone;
    private String email;
    @TableField("password_hash")
    private String passwordHash;
    @TableField("realname_status")
    private Integer realnameStatus;
    @TableField("id_card_hash")
    private String idCardHash;
    @TableField("birth_date")
    private LocalDate birthDate;
    @TableField("avatar_url")
    private String avatarUrl;
    private Integer status;
    private Integer role; // 角色：1买家 2商家 3管理员
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
