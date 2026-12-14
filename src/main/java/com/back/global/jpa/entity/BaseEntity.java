package com.back.global.jpa.entity;

import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.proxy.LazyInitializer;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Getter
public abstract class BaseEntity {
    @Id
    @GeneratedValue(strategy = IDENTITY)
    // 토큰처럼 DB 밖의 값으로 엔티티 객체를 만들 때만 하위 클래스가 id 를 채운다
    @Setter(PROTECTED)
    private int id;

    @CreatedDate
    private LocalDateTime createDate;

    @LastModifiedDate
    private LocalDateTime modifyDate;

    // 지연 로딩 프록시는 실제 엔티티의 하위 클래스이고, 프록시의 id 필드는 채워지지 않는다.
    // 그래서 getClass() 와 id 필드를 그대로 쓰지 않고, 프록시면 초기화 없이 실제 클래스와 식별자를 꺼내 비교한다.
    @Override
    public final boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof BaseEntity that)) return false;
        if (persistentClass(this) != persistentClass(that)) return false;

        return persistentId(this) == persistentId(that);
    }

    @Override
    public final int hashCode() {
        return Integer.hashCode(persistentId(this));
    }

    private static Class<?> persistentClass(BaseEntity entity) {
        LazyInitializer initializer = HibernateProxy.extractLazyInitializer(entity);

        return initializer == null ? entity.getClass() : initializer.getPersistentClass();
    }

    private static int persistentId(BaseEntity entity) {
        LazyInitializer initializer = HibernateProxy.extractLazyInitializer(entity);

        return initializer == null ? entity.id : (Integer) initializer.getInternalIdentifier();
    }
}
