import Foundation

struct NoticeItem: Identifiable, Hashable {
    let id: String
    let title: String
    let body: String
    let pinned: Bool
}

struct TaskItem: Identifiable, Hashable {
    let id: String
    let title: String
    var done: Bool
}

enum SampleStore {
    static let notices = [
        NoticeItem(id: "n-hq-1", title: "본사 위생 점검 안내", body: "냉장고 온도 기록을 확인하세요.", pinned: true),
        NoticeItem(id: "n-staff-1", title: "오픈 체크 변경", body: "우유 입고 확인이 추가되었습니다.", pinned: false),
    ]
    static let tasks = [
        TaskItem(id: "open-1", title: "냉장 온도 확인", done: false),
        TaskItem(id: "close-1", title: "시재 마감", done: false),
    ]
}
