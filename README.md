# ZuiTweak

[English Version](README_en.md)

## 소개
**ZuiTweak**은 Lenovo ZUI 기반 ROM의 설정과 시스템 UI를 조정하는 Xposed 모듈입니다.

## 기능
- **공통**
  1. **카메라 무음 설정 활성화:** 기본 카메라의 소리 설정을 통해 무음 동작이 가능하도록 합니다.
  2. **잠금 화면 바로 가기 제거:** 잠금 화면의 하단 좌우의 바로가기를 제거합니다.
  3. **Game Service 아이콘 제거:** 게임 서비스의 불필요한 아이콘을 제거합니다.
  4. **숨겨진 Display 설정 추가:** 비활성화되어 숨겨진 디스플레이 설정에 모든 설정을 추가합니다.
  5. **작업표시줄 비활성화:** 동작탐색 시 작업 표시줄 표시 기능을 제거합니다. (Unfuck Zui 기능)
     * 주의: 3버튼 탐색기 버튼이 사라짐
  6. **알림 아이콘 변경:** 알림 아이콘의 배경을 테마에 맞게 변경합니다. (Unfuck Zui 기능)
  7. **내장 스피커 Dolby Atmos 비활성화:** 내장 스피커에 대한 Dolby Atmos 비활성화가 가능하도록 합니다. (Unfuck Zui 기능)
  8. **앱 강제 종료 기능 비활성화:** App Switcher에서 제거 시 앱이 강제 종료되지 않도록 합니다. (Unfuck Zui 기능)

- **ROW 전용**
  1. **WLAN 핫스팟 기능 활성화:** WLAN 핫스팟 기능을 활성화합니다.
  2. **Smart Split 기능 활성화:** Smart Split 기능을 활성화합니다.
  3. **배터리 전력 소비 경고 활성화:** 배터리 전력 소비 경고 기능을 활성화합니다.

- **PRC 전용**
  1. **한국어 설정 활성화:** PRC 기반 롬에서 설정 화면에서 한국어 선택이 가능하도록 합니다.
     * 주의: [ZuiTweak-magisk](https://github.com/forumi0721/ZuiTweak-magisk) 또는 CTS를 통한 한글화 필요
  2. **런처 온라인 검색 제거:** PRC 기반 롬에서 런처의 Online 검색 기능을 제거하고 PRC 기반으로 전환합니다.
     * 주의: 좌측 점을 제거하기 위해서는 [Entertainment Space](https://play.google.com/store/search?q=entertainment+space&c=apps&hl=en) 설치 필요
  3. **DocumentUI 강제 종료 수정:** PRC 기반 롬에서 DocumentsUI에서 마우스 드래그 시 발생하는 강제 종료 오류를 수정합니다.
  4. **Smart Rotation 기능 활성화:** Smart Rotation 기능을 활성화합니다.
  5. **Study launcher 비활성화:** Study launcher를 설정화면에서 가립니다.
  6. **PRC 정보 삭제:** 태블릿 정보 등에 보이는 PRC 정보를 제거합니다.
  7. **배터리 아이콘 사라짐 수정:** PRC 기반 롬에서 test_mode 활성화 시 사라지는 배터리 아이콘을 표시합니다.
  8. **Virus Scan 비활성화:** SafeCenter의 Virus Scan 기능을 비활성화합니다. (Unfuck Zui 기능)
  9. **Package Installer 변경:** Package Installer를 AOSP 스타일로 변경합니다. (Unfuck Zui 기능)
  10. **Permission Controller 변경:** Permission Controller를 AOSP 스타일로 변경합니다. (Unfuck Zui 기능)
  11. **앱 권한 화면 변경:** 앱 정보에서 Android 기본 권한 화면을 엽니다. 현재 사용자에만 적용하며 다른 프로필은 기존 화면을 사용합니다.
  12. **권한 관리자 화면 변경:** 개인정보 설정에서 Android 기본 권한 관리자를 엽니다.
  13. **Google Files로 저장공간 확보:** Google Files가 제공되는 경우 저장공간 확보 버튼에서 엽니다.
  14. **화면 켜기 허용:** 특수 앱 액세스에 화면 켜기 권한 설정을 표시합니다.

- **TB371FC 전용**
  1. **키보드 단축키 변경:** PRC 기반 롬에서 fn+E, fn+S, fn+P가 정상 동작하도록 변경합니다.

- **PRC(설정)**
  - root 권한으로 한국어 패치, 홍보 콘텐츠 차단, Google Play 활성화, ZUI 앱 정리, 키보드 매핑, 펜 서비스와 GPS 기능 노출을 선택합니다. 기기·지역·ZUI 버전에 따라 이용 가능한 항목이 다릅니다.
  - 설정에 맞는 전용 모듈을 생성하여 설치·재설치·삭제합니다. 적용에는 재부팅이 필요하며, Xposed 활성화 상태와 root 모듈 상태는 별개입니다.
  - 한국어 RRO는 [RRO 브랜치](https://github.com/forumi0721/ZuiTweak-Xposed/tree/rro)의 기기별 패키지를 다운로드해 검증합니다. 현재 패키지 대상은 TB371FC PRC ZUI 16입니다.
  - 기존 StoneColdConf ZUI 설정을 감지하면 설정을 가져와 기존 모듈에서 해제합니다. 재부팅 후 기존 상태 복구가 끝나면 ZuiTweak 모듈을 설치합니다.

- **트윅**
  - **런처 정렬 새로고침:** 루트 권한으로 ZUI 런처를 다시 컴파일하고 재시작합니다. 정렬 결과는 기기와 후킹 상태에 따라 다를 수 있습니다.

## 요구 사항 및 설치

- Android 14 (API 34) 이상, Lenovo ZUI 기반의 호환 기기와 libxposed API 102를 지원하는 Xposed 환경이 필요합니다.
- Gradle 실행에는 JDK 27이 필요합니다.
- APK를 설치한 뒤 Xposed에서 모듈을 활성화하고 기기를 재시작합니다.
- 런처에서 ZuiTweak을 열어 제공되는 설정을 조정합니다. PRC(설정)의 모듈 기능은 root와 호환되는 모듈 관리자가 필요합니다.

## 빌드

로컬 디버그 APK는 `./build.sh debug`, 서명된 릴리스 APK는 `./build.sh release`로 빌드합니다. 릴리스 서명 정보는 로컬 `~/.bin/KeyStore/`에서 읽습니다. GitHub Actions는 별도 workflow에서 빌드합니다.

## 소스 코드
소스 코드는 GitHub에서 확인할 수 있습니다: [ZuiTweak 소스 코드](https://github.com/forumi0721/ZuiTweak)

## 라이선스
앱 소스는 Apache License v2.0을 따릅니다. 생성 모듈에 포함되는 StoneColdConf 기반 스크립트에는 별도로 GPLv2와 해당 라이선스 파일이 적용됩니다. aapt와 Google Play Store APK는 각각 별도의 권리 및 배포 조건을 따릅니다. 자세한 내용은 [LICENSE](https://github.com/forumi0721/ZuiTweak/blob/main/LICENSE)를 참고하세요.


## 참고
- 무음 기능 활성화는 법적 규제를 따르는 범위 내에서 사용해야 합니다.
- 일부 기능은 기기 및 ROM 버전에 따라 동작하지 않을 수 있습니다.

## 배포 및 문의
최신 APK는 [GitHub Releases](https://github.com/forumi0721/ZuiTweak/releases)에서 받을 수 있습니다. 문의와 문제 보고는 [Issues](https://github.com/forumi0721/ZuiTweak/issues)를 이용하세요.


SystemUI 컨텍스트를 얻는 내부 API 접근에 한해 Android Lint 경고를 한정합니다. 내부 API는 ROM에 따라 달라질 수 있습니다.
