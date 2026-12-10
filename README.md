# Web2Md (Android)

인터넷 검색 결과(네이버·구글 공식 검색 API)와 웹페이지 URL(직접 입력 / 안드로이드 '공유하기' 시트)을 **100% 로컬 처리**로 정제·변환하여 기기의 원하는 폴더(SAF — Documents, Obsidian 볼트 등)에 Markdown(`.md`)으로 저장하는 안드로이드 독립 앱입니다.

## 주요 기능
- **키워드 검색**: 네이버 검색 API(웹문서·블로그·뉴스·백과) 및 Google Custom Search API 지원
- **선택 저장**: 검색 결과에서 원하는 항목만 체크해 **개별 `.md` 저장** 또는 **1개 파일 병합 저장**
- **URL 변환 & 공유하기 연동**: 크롬·네이버 앱 등에서 `공유하기 → Web2Md`로 즉시 변환·미리보기·저장
- **로컬 본문 정제**: Readability4J + Jsoup 기반 광고/메뉴 제거, 네이버 블로그 모바일 URL 자동 전환, 원격 이미지 URL 유지
- **Obsidian 호환 포맷**: YAML Frontmatter(`title`, `source`, `date`, `query`, `tags`) + `YYYYMMDD_제목.md` (중복 시 `_2`, `_3` 자동 번호 부여)
- **API 키 암호화 저장**: 앱 설정 화면에서 입력한 키를 Android Keystore(AES-256-GCM)로 암호화 보관

## APK 빌드 및 설치 (GitHub Actions)
로컬 PC에 Android Studio나 SDK가 없어도 GitHub에 푸시하면 자동으로 테스트 및 APK가 빌드됩니다.
1. 이 폴더를 GitHub 저장소에 푸시합니다.
2. GitHub 저장소의 **Actions** 탭 → **Android CI & APK Build** 워크플로우 실행 결과를 엽니다.
3. 하단 **Artifacts**에서 `Web2Md-debug-apk`를 다운로드해 압축 해제 후 `app-debug.apk`를 안드로이드폰에 설치합니다.

## 앱 초기 설정
1. 앱 실행 후 **설정** 탭으로 이동합니다.
2. **저장 폴더 선택**을 눌러 Documents 또는 Obsidian 볼트 폴더를 지정합니다.
3. 네이버 개발자 센터(`developers.naver.com`) 또는 Google Cloud Console에서 발급한 검색 API 키를 입력하고 저장합니다.
   - *(선택)* 로컬 빌드 시 `local.properties.example`을 `local.properties`로 복사해 기본 키를 미리 주입할 수도 있습니다.
