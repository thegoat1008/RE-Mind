# 커뮤니티 답글

댓글 작성 API의 `parentId`에 답글 대상 댓글 ID를 전달한다. 일반 댓글은 생략하거나 null을 전달한다. 다른 게시글의 댓글과 삭제된 댓글에는 답글을 작성할 수 없다. 답글에 다시 답글을 달면 같은 원댓글 아래 한 단계로 표시한다.

댓글 목록은 원댓글 단위로 페이지를 나누고, 각 원댓글의 `replies`에 답글을 오래된 순으로 반환한다. `totalElements`는 원댓글 수이며 게시글의 `commentCount`는 삭제되지 않은 댓글과 답글의 합계다. 작성자 표시는 닉네임이 아닌 회원 ID로 판단한 `postAuthor`를 사용한다.

원댓글을 삭제해도 다른 사람이 쓴 답글은 유지한다. 원댓글 본문은 지우고 삭제 안내를 표시한다. 마지막 답글까지 삭제되면 삭제 안내도 제거한다. 기존 `@닉네임` 일반 댓글은 대상이 모호하므로 자동 변환하지 않는다. 댓글 좋아요는 기존처럼 브라우저 상태에만 보관한다.

## DB 반영

로컬 `community-local` 프로필은 Hibernate update로 새 컬럼과 인덱스를 생성한다. 운영 환경의 validate 모드에서는 배포 전에 아래 변경을 DB 관리 절차에 따라 적용한다. 이 작업에서는 운영 DB를 변경하지 않았다. 프런트엔드와 백엔드는 함께 반영해야 한다.

```sql
ALTER TABLE community_comments ADD COLUMN parent_id BIGINT NULL;
ALTER TABLE community_comments ADD COLUMN deleted BOOLEAN NULL;
CREATE INDEX idx_community_comments_parent ON community_comments (post_id, parent_id);
```

기존 행의 null `deleted`는 삭제되지 않은 댓글로 취급한다.
