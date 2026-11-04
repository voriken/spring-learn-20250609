# 1주차
작업 없음

# 2주차
Spring Boot 개발환경 세팅 및 기본 Attr 기능 테스트 완료

## 배운 사항들
- SSR (서버 사이드 랜더링) 방식에서 어떻게 HTML이 작동되는지.
    기존에 React만 해봤었는데, 이번에 스프링부트 해보니까 좀 신기했음. 근데 React 보다 장점이 있는지는 아직 잘 모르겠음.

- Java 세팅 및 MVC 구조
- 디버깅 및 라우팅(Controller)

# 9주차
게시판(CRUD) + 본인 확인 완료

## 작업 내용
- `Post` 엔티티 (posts 테이블, `@ManyToOne` 으로 작성자 `Member` 연결)
- `PostForm` DTO, `PostRepository`, `PostService`, `BoardController`
- 게시판 화면 : 목록(`/board`) · 상세(`/board/{id}`) · 글쓰기/수정 공용 폼 · 404 화면
- 목록·상세는 누구나, 글쓰기·수정·삭제는 로그인 필요 (`SecurityConfig`)
- 본인 확인 : 수정은 글쓴이만, 삭제는 글쓴이 또는 관리자 → 아니면 403
- 연습문제 ① 조회수 : 상세를 열 때마다 `viewCount` 1 증가
- 연습문제 ② 내가 쓴 글 : `GET /board/my`, `findByAuthor_UsernameOrderByIdDesc`

## 배운 사항들
- 화면에서 버튼만 숨기는 것은 보안이 아니다. 주소만 바꿔 들어오면 그대로 뚫리므로 서버(서비스 계층)가 "로그인한 사람 = 글쓴이" 를 반드시 확인해야 한다.
- 역할(ROLE) 기준 권한은 URL 규칙으로 막을 수 있지만, 글마다 주인이 다른 "소유자" 기준 권한은 DB를 봐야 하므로 서비스 코드에서 검사한다.
- HTML 폼은 GET/POST 만 보낼 수 있어 수정·삭제는 `/edit`, `/delete` 를 주소 끝에 붙인다. REST API 였다면 PATCH/DELETE.
- JPA `save()` 는 id 가 없으면 INSERT, 있으면 UPDATE. 수정 전용 메서드가 따로 없다.