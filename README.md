# 항해일지 (Voyage Log)

**자동 기록 + 최소 입력 + 나중에 증빙 가능**

## 핵심 기능

### ✅ 구현 완료 (v1.0)

1. **자동 항해 시작/종료**
   - GPS 속도 3 knot 이상 → 자동 출항
   - 1 knot 이하 5분 유지 → 자동 귀항
   - 수동 출항/귀항 버튼 제공

2. **위치 기반 자동 로그**
   - 10분마다 또는 1km마다 자동 포인트 기록
   - 위도/경도, 속도(SOG), 방향(COG) 저장

3. **백그라운드 기록**
   - Foreground Service로 앱 종료/백그라운드에서도 계속 기록
   - SQLite(Room) 로컬 저장, 오프라인 기본

4. **항해 목록**
   - 출항/귀항 시각, 거리, 시간, 최고속도 표시

### 📋 추후 구현 예정

- 수동 입력 로그 (날씨, 파고, 사고, 어획량, 연료)
- 항해 통계 (일별/월별)
- 항해 재생 (지도 위 트랙 재생)
- 클라우드 백업

## 프로젝트 구조

```
VoyageLog/
├── data/database/     # Room 엔티티, DAO
├── data/repository/   # VoyageRepository
├── recorder/          # VoyageRecorderManager (자동 시작/종료 로직)
├── service/           # VoyageRecordingService (Foreground)
└── ui/                # Compose UI
```

## 빌드

Android Studio에서 `VoyageLog` 폴더를 프로젝트로 열고 빌드.

## 권한

- 위치 (필수): 자동 항해 감지 및 경로 기록
- Foreground Service Location: 백그라운드 기록
