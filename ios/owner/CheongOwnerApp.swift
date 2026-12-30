import SwiftUI

@main
struct CheongOwnerApp: App {
    @StateObject private var model = OwnerModel()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .tint(Theme.ink)
        }
    }
}

final class OwnerModel: ObservableObject {
    @Published var signedIn = false
    @Published var path: [Route] = []
    @Published var handledMessage = ""
    @Published var notices = SampleStore.notices
    @Published var tasks = SampleStore.tasks
    @Published var readIds: Set<String> = []

    func open(_ url: URL) {
        let parts = url.path.split(separator: "/").map(String.init)
        guard url.host == "notice" || url.host == "task", parts.count == 2 else { return }
        if url.host == "notice" {
            if readIds.contains(parts[1]) { handledMessage = "처리 완료" }
            path = [.notice(parts[1])]
        } else {
            if tasks.first(where: { $0.id == parts[1] })?.done == true { handledMessage = "처리 완료" }
            path = [.task(parts[1])]
        }
    }
}

enum Route: Hashable {
    case notice(String)
    case task(String)
    case ledger
    case stock
    case shifts
}

struct RootView: View {
    @EnvironmentObject private var model: OwnerModel

    var body: some View {
        if model.signedIn {
            OwnerHome()
        } else {
            LoginView()
        }
    }
}

struct LoginView: View {
    @EnvironmentObject private var model: OwnerModel
    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 16) {
                Text("매장 운영센터 · 점주용").font(.title.bold()).foregroundStyle(Theme.ink)
                Text("가상A점 · 가상B점").foregroundStyle(Theme.muted)
                Text("예시 화면입니다. Firebase 키는 들어 있지 않습니다.").foregroundStyle(Theme.muted)
                Button("점주로 보기") { model.signedIn = true }
                    .buttonStyle(.borderedProminent)
            }
            .padding()
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Theme.canvas)
        }
    }
}
