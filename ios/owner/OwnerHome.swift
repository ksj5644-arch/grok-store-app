import SwiftUI

struct OwnerHome: View {
    @EnvironmentObject private var model: OwnerModel

    var body: some View {
        NavigationStack(path: $model.path) {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("확인 완료 · 마지막 갱신 한국시간").font(.caption).foregroundStyle(Theme.muted)
                    if !model.handledMessage.isEmpty {
                        Text(model.handledMessage).foregroundStyle(Theme.warning)
                    }
                    card("품절 위험", "서울우유 · 수량 2개")
                    card("미완료 체크리스트", "냉장 온도 확인, 시재 마감")
                    card("읽지 않은 본사 공지", "본사 위생 점검 안내")
                    card("근무 공백", "가상B점 저녁 확인 필요")
                    card("정산 불일치", "가상B점 카드 입금 미확인")
                    NavigationLink("공지", value: Route.notice("n-hq-1"))
                    NavigationLink("체크리스트", value: Route.task("open-1"))
                    NavigationLink("재고·발주", value: Route.stock)
                    NavigationLink("근무", value: Route.shifts)
                    NavigationLink("손익·장부", value: Route.ledger)
                    Button("로그아웃", role: .destructive) {
                        model.signedIn = false
                        model.path = []
                    }
                }
                .padding()
            }
            .background(Theme.canvas)
            .navigationTitle("오늘")
            .navigationDestination(for: Route.self) { route in
                switch route {
                case .notice(let id): NoticeDetail(id: id)
                case .task(let id): TaskDetail(id: id)
                case .ledger: LedgerView()
                case .stock: SimplePage(title: "재고·발주", bodyText: "품절 위험 품목을 발주 초안에 넣고, 입고 확인 시 재고를 올립니다.")
                case .shifts: SimplePage(title: "근무", bodyText: "교대 요청, 수락, 승인 후 근무표가 바뀝니다. 공휴일은 근무표에 표시합니다.")
                }
            }
        }
    }

    private func card(_ title: String, _ text: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title).font(.headline).foregroundStyle(Theme.ink)
            Text(text).foregroundStyle(Theme.muted)
        }
        .padding()
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Theme.card, in: RoundedRectangle(cornerRadius: 12))
    }
}

struct NoticeDetail: View {
    @EnvironmentObject private var model: OwnerModel
    let id: String
    var body: some View {
        let notice = model.notices.first { $0.id == id }
        VStack(alignment: .leading, spacing: 12) {
            Text(notice?.title ?? "공지 없음").font(.title2.bold()).foregroundStyle(Theme.ink)
            Text(notice?.body ?? "").foregroundStyle(Theme.muted)
            Text(model.readIds.contains(id) ? "읽음" : "읽지 않음").foregroundStyle(Theme.warning)
            Button("읽음 표시") { model.readIds.insert(id) }
            Spacer()
        }
        .padding()
        .background(Theme.canvas)
        .navigationTitle("공지")
    }
}

struct TaskDetail: View {
    @EnvironmentObject private var model: OwnerModel
    let id: String
    @State private var confirm = false
    var body: some View {
        let task = model.tasks.first { $0.id == id }
        VStack(alignment: .leading, spacing: 12) {
            Text(task?.title ?? "업무 없음").font(.title2.bold())
            Text(task?.done == true ? "처리 완료" : "미완료")
            Button("확인 완료") { confirm = true }
            Spacer()
        }
        .padding()
        .background(Theme.canvas)
        .alert("확인 완료로 표시할까요?", isPresented: $confirm) {
            Button("취소", role: .cancel) {}
            Button("완료") {
                if let index = model.tasks.firstIndex(where: { $0.id == id }) {
                    model.tasks[index].done = true
                }
            }
        }
    }
}

struct LedgerView: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("점주 장부").font(.title2.bold())
            Text("가상A 인건비 1,200,000원")
            Text("가상B 카드 입금 미확인").foregroundStyle(Theme.warning)
            Text("수정 시 확인 후 저장하고, 누가·언제·이전·이후를 남깁니다.")
                .foregroundStyle(Theme.muted)
            Spacer()
        }
        .padding()
        .background(Theme.canvas)
    }
}

struct SimplePage: View {
    let title: String
    let bodyText: String
    var body: some View {
        Text(bodyText).padding().frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading).background(Theme.canvas).navigationTitle(title)
    }
}
