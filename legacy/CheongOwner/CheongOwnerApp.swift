import SwiftUI
import UIKit
import Foundation
import CryptoKit
import Charts
import UniformTypeIdentifiers

// Firebase client configuration is public; access is enforced by the existing server rules.
// No passwords, administrator keys or server-writer credentials are embedded.
private let project = "store-operations-owner"
private let apiKey = "AIzaSyCVHHGdZH61bvYwTovnnbXJwaYX6OtqFvs"
private let ownerID = "YeSebygpKcPzaN3Hu3EKqKJd8AK2"
private let stores = ["부평오거리점", "인천계산역점"]
private typealias JSON = [String: Any]

private enum AppError: Error { case unauthorized, invalid, server(Int), verification }
private func sha(_ s: String) -> String { SHA256.hash(data: Data(s.utf8)).map { String(format: "%02x", Int($0)) }.joined() }
private func fsText(_ value: String) -> JSON { ["stringValue": value] }
private func fsMoney(_ value: Int64?) -> JSON { if let value = value { return ["integerValue": String(value)] }; return ["nullValue": NSNull()] }
private func stringField(_ f: JSON, _ key: String) -> String { (f[key] as? JSON)?["stringValue"] as? String ?? "" }
private func moneyField(_ f: JSON, _ key: String) -> Int64? { guard let v = (f[key] as? JSON)?["integerValue"] else { return nil }; return Int64(String(describing:v)) }
private func won(_ amount: Int64?) -> String { amount.map { $0.formatted(.number.locale(Locale(identifier:"ko_KR"))) + "원" } ?? "미확인" }
private func dateKey(_ date: Date = Date()) -> String {
    let f = DateFormatter(); f.locale = Locale(identifier: "en_US_POSIX"); f.timeZone = TimeZone(identifier: "Asia/Seoul"); f.dateFormat = "yyyy-MM-dd"; return f.string(from: date)
}
private func koreanTime(_ s: String) -> String {
    let parser = ISO8601DateFormatter(); parser.formatOptions = [.withInternetDateTime,.withFractionalSeconds]
    let standard = ISO8601DateFormatter()
    guard let d = parser.date(from:s) ?? standard.date(from:s) else { return s }
    let f = DateFormatter(); f.locale = Locale(identifier:"ko_KR"); f.timeZone = TimeZone(identifier:"Asia/Seoul"); f.dateFormat = "yyyy.MM.dd HH:mm"; return f.string(from:d)
}
private func match(_ pattern: String, _ s: String) -> [String]? {
    guard let regex = try? NSRegularExpression(pattern:pattern), let m = regex.firstMatch(in:s,range:NSRange(s.startIndex...,in:s)) else { return nil }
    return (0..<m.numberOfRanges).map { Range(m.range(at:$0),in:s).map { String(s[$0]) } ?? "" }
}
private struct FirebaseDocument {
    let name:String; let fields:JSON
    init(_ json:JSON) throws { guard let f = json["fields"] as? JSON else { throw AppError.invalid }; fields=f; name=json["name"] as? String ?? "" }
    var id:String { name.split(separator:"/").last.map(String.init) ?? "" }
    var content:String { stringField(fields,"content") }
    var updated:String { stringField(fields,"updatedAt") }
}
private final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse, newRequest request: URLRequest, completionHandler: @escaping (URLRequest?) -> Void) { completionHandler(nil) }
}
@MainActor private final class OwnerAPI: ObservableObject {
    @Published private(set) var signedIn = false
    private var token = "", refreshToken = ""
    private var expiration = Date.distantPast
    private var generation = 0
    private let http = URLSession(configuration: .ephemeral, delegate: NoRedirect(), delegateQueue: nil)
    private var root:String { "https://firestore.googleapis.com/v1/projects/\(project)/databases/(default)/documents" }
    private func request(_ url:URL, method:String="GET", payload:JSON?=nil, form:Data?=nil, bearer:String?=nil) async throws -> JSON {
        guard url.scheme == "https", ["identitytoolkit.googleapis.com","securetoken.googleapis.com","firestore.googleapis.com"].contains(url.host ?? "") else { throw AppError.invalid }
        var r=URLRequest(url:url);r.httpMethod=method;r.timeoutInterval=20;r.cachePolicy = .reloadIgnoringLocalCacheData
        r.setValue("application/json",forHTTPHeaderField:"Accept")
        if let bearer=bearer { r.setValue("Bearer "+bearer,forHTTPHeaderField:"Authorization") }
        if let payload=payload { r.httpBody=try JSONSerialization.data(withJSONObject:payload);r.setValue("application/json",forHTTPHeaderField:"Content-Type") }
        if let form=form { r.httpBody=form;r.setValue("application/x-www-form-urlencoded",forHTTPHeaderField:"Content-Type") }
        let (data,response)=try await http.data(for:r)
        guard let res=response as? HTTPURLResponse,(200...299).contains(res.statusCode) else { throw AppError.server((response as? HTTPURLResponse)?.statusCode ?? 0) }
        guard data.count<4_000_000, let obj=try JSONSerialization.jsonObject(with:data) as? JSON else { throw AppError.invalid }
        return obj
    }
    func signIn(email:String,password:String) async throws {
        signOut(); let g=generation
        do {
            let url=URL(string:"https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="+apiKey)!
            let a=try await request(url,method:"POST",payload:["email":email,"password":password,"returnSecureToken":true])
            guard g==generation, a["localId"] as? String == ownerID,let id=a["idToken"] as? String,let refresh=a["refreshToken"] as? String else { throw AppError.unauthorized }
            token=id;refreshToken=refresh;expiration=Date().addingTimeInterval(Double(a["expiresIn"] as? String ?? "") ?? 3600)
            let test=try await document("owner_data/connection_test")
            guard g==generation,stringField(test.fields,"status")=="ready" else { throw AppError.unauthorized }
            signedIn=true
        } catch { if g==generation { signOut() }; throw error }
    }
    func signOut() { generation += 1;signedIn=false;token="";refreshToken="";expiration = .distantPast }
    private func bearer() async throws -> String {
        guard !token.isEmpty,!refreshToken.isEmpty else { throw AppError.unauthorized }
        if expiration.timeIntervalSinceNow>=60 { return token }
        let g=generation
        var components=URLComponents();components.queryItems=[URLQueryItem(name:"grant_type",value:"refresh_token"),URLQueryItem(name:"refresh_token",value:refreshToken)]
        guard let body=components.percentEncodedQuery?.replacingOccurrences(of:"+",with:"%2B").data(using:.utf8) else { throw AppError.invalid }
        let a=try await request(URL(string:"https://securetoken.googleapis.com/v1/token?key="+apiKey)!,method:"POST",form:body)
        guard g==generation,a["user_id"] as? String == ownerID,let id=a["id_token"] as? String, let rf=a["refresh_token"] as? String else { throw AppError.unauthorized }
        token=id;refreshToken=rf;expiration=Date().addingTimeInterval(Double(a["expires_in"] as? String ?? "") ?? 3600)
        return id
    }
    func document(_ path:String) async throws -> FirebaseDocument {
        let g=generation;let t=try await bearer()
        guard let url=URL(string:root+"/"+path) else { throw AppError.invalid }
        let obj=try await request(url,bearer:t)
        guard generation==g else { throw AppError.unauthorized }; return try FirebaseDocument(obj)
    }
    func list(_ collection:String) async throws -> [FirebaseDocument] {
        guard ["owner_checks","owner_ledger"].contains(collection) else { throw AppError.invalid }
        let g=generation; var next="";var docs:[FirebaseDocument]=[]
        for _ in 0..<100 {
            var c=URLComponents(string:root+"/"+collection)!;c.queryItems=[URLQueryItem(name:"pageSize",value:"100")]+(next.isEmpty ? []:[URLQueryItem(name:"pageToken",value:next)])
            let t=try await bearer();let obj=try await request(c.url!,bearer:t)
            guard g==generation else { throw AppError.unauthorized }
            docs += try (obj["documents"] as? [JSON] ?? []).map(FirebaseDocument.init)
            next=obj["nextPageToken"] as? String ?? ""; if next.isEmpty { return docs }
        };throw AppError.invalid
    }
    func commit(collection:String,key:String,fields:JSON) async throws -> FirebaseDocument {
        guard signedIn,["owner_checks","owner_ledger"].contains(collection),match("^[a-f0-9]{64}$",key) != nil else { throw AppError.unauthorized }
        let g=generation;let t=try await bearer()
        let out=try await request(URL(string:root+":commit")!,method:"POST",payload:["writes":[["update":["name":"projects/\(project)/databases/(default)/documents/\(collection)/\(key)","fields":fields],"updateTransforms":[["fieldPath":"updatedAt","setToServerValue":"REQUEST_TIME"]]]]],bearer:t)
        guard g==generation,(out["writeResults"] as? [JSON])?.count==1 else { throw AppError.verification }
        return try await document(collection+"/"+key)
    }
}

private struct RowData: Identifiable {
    let id=UUID();let text:String;let date:String;var details:[String]=[]
    init(_ text:String) { self.text=text;date=match("^(\\d{4}-\\d{2}-\\d{2})(?:\\s|$)",text)?[1] ?? "" }
}
private struct RowGroup: Identifiable { let id=UUID();let section:String;let store:String;var rows:[RowData]=[] }
private struct ParsedData {
    var source="";var groups:[RowGroup]=[]
    init(_ content:String) {
        let headings:Set<String>=["당일 조회 매출","당일 조회 (마감 아님)","최근 마감 매출","확정 마감 자료","최근 발주·정산","확정 근무표","교육·업무","시간대별 매출","상품별 매출","확정 마감 순매출","확인된 발주 정산","발주 대비 OMS 정산","확정 마감 자료 (각 월별, 확보된 일자만)","월별 매출 원본 (조회 기준)"]
        var section="",store="",blank=false;var makeGroup=true
        for raw in content.components(separatedBy:.newlines) {
            var line=raw.trimmingCharacters(in:.whitespacesAndNewlines)
            if line.isEmpty { blank=true;continue }
            if line.hasPrefix("운영 자료 기준 ") { source=String(line.dropFirst("운영 자료 기준 ".count));continue }
            if headings.contains(line) { section=line;store="";makeGroup=true;blank=false;continue }
            if stores.contains(line) { store=line;makeGroup=true;blank=false;continue }
            if let s=stores.first(where:{line.hasPrefix($0+" | ")}) { store=s;line=String(line.dropFirst(s.count+3));makeGroup=true }
            if makeGroup || groups.isEmpty { groups.append(RowGroup(section:section,store:store));makeGroup=false }
            let i=groups.count-1
            let cont = !groups[i].rows.isEmpty && !blank && (["조회 ","출처 ","크레페 ","실제 입고","인건비·","카드·배달","월말 손익"].contains(where:{line.hasPrefix($0)}) || ((section.isEmpty || section=="교육·업무") && match("^\\d{4}-\\d{2}-\\d{2}(?:\\s|$)",line)==nil && !line.contains(" | ") && line != "자료 없음"))
            if cont { groups[i].rows[groups[i].rows.count-1].details.append(line) } else { groups[i].rows.append(RowData(line)) };blank=false
        }
    }
}
private struct CheckItem: Identifiable {
    let kind:String,store:String,date:String,title:String,detail:String,identity:String
    var id:String { sha(kind+"\n"+store+"\n"+date+"\n"+identity) }
    static func notices(_ content:String)->[CheckItem] {
        var date="",title="",body:[String]=[],out:[CheckItem]=[]
        func flush() { guard !title.isEmpty else { return };let d=body.joined(separator:"\n").trimmingCharacters(in:.whitespacesAndNewlines);out.append(.init(kind:"notice",store:"",date:date,title:title,detail:d,identity:title+"\n"+d)) }
        for l in content.components(separatedBy:.newlines) {
            if l.hasPrefix("운영 자료 기준 ") { continue }
            if let x=match("^(\\d{4}-\\d{2}-\\d{2}) \\| (.+)$",l.trimmingCharacters(in:.whitespaces)) { flush();date=x[1];title=x[2];body=[] }
            else if !title.isEmpty { body.append(l) }
        };flush();return unique(out).sorted{$0.date>$1.date}
    }
    static func tasks(manage:String,orders:String,stock:String)->[CheckItem] {
        var out:[CheckItem]=[]
        for g in ParsedData(manage).groups where !g.store.isEmpty { for r in g.rows {
            let full=r.text+" "+r.details.joined(separator:" ")
            guard ["확인 대기","확인 필요","채용 필요","일정 확정","미확인"].contains(where:{full.contains($0)}) else { continue }
            let f=r.text.components(separatedBy:" | ");guard f.count>=2 else {continue}
            let title=f[0],status=f.last!
            out.append(.init(kind:"task",store:g.store,date:"",title:"업무 및 일정 확인 · "+title,detail:full,identity:"manage|"+title+"|"+f.dropLast().joined(separator:"|")+"|"+status))
        }}
        for g in ParsedData(orders).groups where !g.store.isEmpty { for r in g.rows where !r.date.isEmpty && r.text.contains("발주 ") {
            let full=r.text+"\n"+r.details.joined(separator:"\n")
            if full.contains("정산 미확인") { out.append(.init(kind:"task",store:g.store,date:r.date,title:"발주 정산 확인",detail:full,identity:"order-settlement|"+r.text)) }
            else if full.contains("정산 ") && full.contains("실제 입고 미확인") { out.append(.init(kind:"task",store:g.store,date:r.date,title:"실제 입고 여부 확인"+(r.date>dateKey() ? " (예정)":""),detail:full,identity:"order-receipt|"+r.text)) }
        }}
        for g in ParsedData(stock).groups where !g.store.isEmpty { for r in g.rows {
            let full=r.text+" "+r.details.joined(separator:" ")
            if r.text.contains(" | ") && (full.contains("확인 필요") || full.contains("미확인")) {out.append(.init(kind:"task",store:g.store,date:r.date,title:"재고 확인 · "+r.text.components(separatedBy:" | ")[0],detail:full,identity:"stock|"+full))}
        }}
        return unique(out)
    }
    private static func unique(_ a:[CheckItem])->[CheckItem] { var seen=Set<String>();return a.filter{seen.insert($0.id).inserted} }
}
private struct LedgerEntry: Identifiable, Equatable {
    let store:String,month:String,kind:String,category:String
    var amount:Int64?=nil,expected:Int64?=nil,received:Int64?=nil
    var id:String { sha("ledger|"+store+"|"+month+"|"+kind+"|"+category) }
    var fields:JSON { ["store":fsText(store),"month":fsText(month),"kind":fsText(kind),"category":fsText(category),"amount":fsMoney(amount),"expected":fsMoney(expected),"received":fsMoney(received)] }
    static func from(_ f:JSON)->LedgerEntry { .init(store:stringField(f,"store"),month:stringField(f,"month"),kind:stringField(f,"kind"),category:stringField(f,"category"),amount:moneyField(f,"amount"),expected:moneyField(f,"expected"),received:moneyField(f,"received")) }
    static let costs=[AmountCategory(id:"labor",label:"인건비"),.init(id:"goods",label:"실제 재료비"),.init(id:"rent",label:"임대료"),.init(id:"utilities",label:"공과금"),.init(id:"fees",label:"카드·배달 수수료"),.init(id:"other",label:"기타 비용")]
    static let payments=[AmountCategory(id:"card",label:"카드"),.init(id:"delivery",label:"배달"),.init(id:"cash",label:"현금"),.init(id:"other",label:"기타")]
    var label:String { (kind=="cost" ? Self.costs:Self.payments).first{$0.id==category}?.label ?? category }
    var difference:Int64? { if let e=expected,let r=received { return r-e }; return nil }
}
private struct MenuItem: Identifiable, Hashable { let id:String,title:String,icon:String }
private let menu:[MenuItem]=[
.init(id:"dashboard",title:"종합 현황",icon:"square.grid.2x2"),.init(id:"checks",title:"점주 체크리스트",icon:"checklist"),.init(id:"sales",title:"당일·마감 매출",icon:"chart.bar.xaxis"),.init(id:"profit",title:"손익·인건비",icon:"chart.pie"),.init(id:"orders",title:"발주·정산",icon:"shippingbox"),.init(id:"stock",title:"재고 관리",icon:"tray.full"),.init(id:"staff",title:"근무·교육",icon:"calendar"),.init(id:"notices",title:"본사 공지",icon:"bell"),.init(id:"staffnotices",title:"직원 공지",icon:"person.2"),.init(id:"analytics",title:"매출 분석",icon:"chart.line.uptrend.xyaxis"),.init(id:"reconcile",title:"정산 대조",icon:"creditcard"),.init(id:"manage",title:"운영 기록",icon:"list.bullet.clipboard"),.init(id:"documents",title:"문서 보관",icon:"folder"),.init(id:"closing",title:"월말 결산",icon:"doc.text")]

@main struct CheongOwnerApp: App {
    @StateObject private var api=OwnerAPI()
    @Environment(\.scenePhase) private var scenePhase
    var body: some Scene { WindowGroup { 
        ZStack {
            if api.signedIn { OwnerHome().environmentObject(api) } else { LoginView().environmentObject(api) }
            if scenePhase != .active { Color(uiColor:.systemBackground).ignoresSafeArea().overlay(Image(systemName:"lock.shield.fill").font(.largeTitle)) }
        }.preferredColorScheme(.dark)
    } }
}
private struct LoginView:View {
    @EnvironmentObject private var api:OwnerAPI
    @State private var email=""
    @State private var password=""
    @State private var error=""
    @State private var busy=false
    var body:some View { NavigationStack { Form {
        Section { Text("매장 운영센터 (점주용)").font(.title.bold());Text("부평오거리점 · 인천계산역점").foregroundStyle(.secondary);Text("안드로이드에서 설정한 앱 전용 계정으로 로그인하세요.") }
        Section("점주 인증") {
            TextField("이메일",text:$email).keyboardType(.emailAddress).textContentType(.username).textInputAutocapitalization(.never).autocorrectionDisabled()
            SecureField("앱 전용 비밀번호",text:$password).textContentType(.password)
            Button { let p=password;password="";busy=true;error="";Task { defer{busy=false};do { try await api.signIn(email:email.trimmingCharacters(in:.whitespaces),password:p) }catch{self.error="로그인 또는 점주 권한을 확인할 수 없습니다."} } } label:{ if busy {ProgressView()}else{Text("로그인").frame(maxWidth:.infinity)} }.disabled(busy || email.isEmpty || password.isEmpty)
            if !error.isEmpty { Text(error).foregroundStyle(.orange) }
        };Section {Text("비밀번호와 로그인 토큰은 기기에 영구 저장하지 않습니다.").font(.footnote)}
    }.navigationTitle("점주용") } }
}
private struct OwnerHome:View {
    @EnvironmentObject private var api:OwnerAPI
    var body:some View {
        NavigationStack {
            ScrollView { VStack(alignment:.leading,spacing:16) {
                Text("두 매장 운영").font(.largeTitle.bold());Text("점주 인증 완료 · 비공개 자료").foregroundStyle(.secondary)
                LazyVGrid(columns:[GridItem(.adaptive(minimum:148),spacing:12)],spacing:12) {
                    ForEach(menu) { item in NavigationLink(value:item) {
                        VStack(alignment:.leading,spacing:9){Image(systemName:item.icon).font(.title2).foregroundStyle(.yellow);Text(item.title).font(.headline).foregroundStyle(.primary)}.frame(maxWidth:.infinity,minHeight:70,alignment:.leading).padding(14).background(Color(uiColor:.secondarySystemGroupedBackground),in:RoundedRectangle(cornerRadius:16))
                    }.buttonStyle(.plain) }
                }
                Button("로그아웃",role:.destructive){api.signOut()}.buttonStyle(.bordered).frame(maxWidth:.infinity)
            }.padding() }.navigationTitle("매장 운영센터").navigationBarTitleDisplayMode(.inline)
            .navigationDestination(for:MenuItem.self){ item in
                if ["checks","notices"].contains(item.id) { ChecksView(item:item) }
                else { ModuleView(item:item) }
            }
        }
    }
}
private struct SalesPoint:Identifiable { let id=UUID();let store:String,label:String;let amount:Int64 }
private struct AmountCategory: Identifiable { let id:String;let label:String }
private struct ModuleView:View {
    let item:MenuItem; @EnvironmentObject private var api:OwnerAPI
    @State private var parsed=ParsedData("")
    @State private var updated=""
    @State private var store=""
    @State private var date=""
    @State private var search=""
    @State private var error=""
    @State private var loading=false
    @State private var chartSection=""
    @State private var exportDoc: SheetDocument?
    @State private var exportPresented=false
    private var dates:[String]{ Array(Set(parsed.groups.filter{store.isEmpty || $0.store.isEmpty || $0.store==store}.flatMap{$0.rows.map(\.date)}.filter{!$0.isEmpty})).sorted() }
    private var filtered:[RowGroup] { parsed.groups.filter{store.isEmpty || $0.store.isEmpty || $0.store==store}.map { g in
        var copy=g;copy.rows=g.rows.filter{r in (date.isEmpty || r.date.isEmpty || r.date==date) && (search.isEmpty || (r.text+" "+r.details.joined(separator:" ")).localizedCaseInsensitiveContains(search))};return copy
    }.filter{!$0.rows.isEmpty} }
    private var chartSections:[String] {
        switch item.id {
        case "dashboard":return ["당일 조회 매출","최근 마감 매출"]
        case "sales":return ["당일 조회 (마감 아님)","확정 마감 자료"]
        case "analytics":return ["시간대별 매출","상품별 매출"]
        case "closing":return ["월별 매출 원본 (조회 기준)","확정 마감 자료 (각 월별, 확보된 일자만)"]
        case "profit":return ["확정 마감 순매출"]
        case "reconcile":return ["발주 대비 OMS 정산"]
        default:return []
        }
    }
    private var chosenSection:String {chartSections.contains(chartSection) ? chartSection : (chartSections.first ?? "")}
    private var salesPoints:[SalesPoint] {
        if !["dashboard","sales","analytics","closing","profit","orders","reconcile"].contains(item.id){return []}
        var points:[SalesPoint]=[];var seen=Set<String>()
        for g in filtered where !g.store.isEmpty && (chosenSection.isEmpty || g.section == chosenSection) { for r in g.rows {
            let metric:String
            if item.id=="analytics" { metric=g.section=="상품별 매출" ? "/\\s*([0-9,]+)원" : "\\|\\s*([0-9,]+)원" }
            else if item.id=="profit" {metric="([0-9,]+)원"}
            else if item.id=="orders" || item.id=="reconcile" {metric="발주\\s*([0-9,]+)원"}
            else {metric="총매출\\s*([0-9,]+)원"}
            guard let m=match(metric,r.text),let amount=Int64(m[1].replacingOccurrences(of:",",with:"")) else{continue}
            let label=item.id=="analytics" ? String(r.text.components(separatedBy:" | ").first ?? r.text) : (g.section=="월별 매출 원본 (조회 기준)" ? (r.text.components(separatedBy:" | ").dropFirst().first ?? r.date) : (r.date.isEmpty ? String(r.text.prefix(18)):r.date))
            let key=g.store+"|"+g.section+"|"+label
            if seen.insert(key).inserted {points.append(.init(store:g.store,label:label,amount:amount))}
        }};return Array(points.prefix(24))
    }
    func load() async { guard !loading else{return};loading=true;error="";defer{loading=false};do {let d=try await api.document("owner_data/"+item.id);parsed=ParsedData(d.content);updated=d.updated;if !date.isEmpty && !dates.contains(date){date=""}}catch{parsed=ParsedData("");updated="";self.error="서버에서 확인된 자료를 가져오지 못했습니다. 이전 수치로 대체하지 않습니다."} }
    var body:some View {
        ScrollView { VStack(alignment:.leading,spacing:14) {
            if loading {ProgressView().frame(maxWidth:.infinity)}
            if !error.isEmpty {Text(error).foregroundStyle(.orange)}
            if !updated.isEmpty { Text("갱신: "+koreanTime(updated)).font(.caption).foregroundStyle(.secondary) }
            if !parsed.source.isEmpty {Text("원본 자료 기준: "+parsed.source).font(.caption).foregroundStyle(.secondary)}
            Picker("매장",selection:$store){Text("전체").tag("");ForEach(stores,id:\.self){Text($0).tag($0)}}.pickerStyle(.menu)
            if !dates.isEmpty {Picker("날짜",selection:$date){Text("전체 날짜").tag("");ForEach(dates,id:\.self){Text($0).tag($0)}}.pickerStyle(.menu)}
            TextField("자료 검색",text:$search).textFieldStyle(.roundedBorder)
            if chartSections.count>1 { Picker("그래프 종류",selection:$chartSection){Text(chartSections[0]).tag("");ForEach(Array(chartSections.dropFirst()),id:\.self){Text($0).tag($0)}}.pickerStyle(.menu) }
            if !salesPoints.isEmpty {
                VStack(alignment:.leading) {Text(chosenSection.isEmpty ? "발주 금액 (확인 자료)":chosenSection).font(.headline)
                    Chart(salesPoints){p in BarMark(x:.value("날짜",p.label),y:.value("금액",p.amount)).foregroundStyle(by:.value("매장",p.store)).position(by:.value("매장",p.store))}.chartXAxis{AxisMarks(values:.automatic(desiredCount:4))}.frame(height:220)
                    Text("확인된 원본 수치만 표시 · 최대 24항목").font(.caption).foregroundStyle(.secondary)
                }.padding().background(Color(uiColor:.secondarySystemGroupedBackground),in:RoundedRectangle(cornerRadius:16))
            }
            if ["profit","reconcile","closing"].contains(item.id) { LedgerPanel(mode:item.id,store:store).id(item.id+"|"+store) }
            ForEach(filtered) { g in
                VStack(alignment:.leading,spacing:10){ if !g.section.isEmpty{Text(g.section).font(.caption).foregroundStyle(.secondary)};if !g.store.isEmpty{Text(g.store).font(.headline).foregroundStyle(.yellow)}
                    ForEach(g.rows){r in
                        VStack(alignment:.leading,spacing:5){if !r.date.isEmpty{Text(r.date).font(.caption).foregroundStyle(.secondary)}
                            Text(r.date.isEmpty ? r.text : String(r.text.dropFirst(r.date.count)).trimmingCharacters(in:.whitespaces)).font(.body)
                            ForEach(Array(r.details.enumerated()),id:\.offset){d in Text(d.element).font(.footnote).foregroundStyle(.secondary)}}
                        if g.rows.last?.id != r.id {Divider()}
                    }
                }.padding(14).frame(maxWidth:.infinity,alignment:.leading).background(Color(uiColor:.secondarySystemGroupedBackground),in:RoundedRectangle(cornerRadius:16))
            }
            if filtered.isEmpty && !loading && error.isEmpty{Text("선택 조건에서 확인된 자료가 없습니다.").foregroundStyle(.secondary)}
            if !filtered.isEmpty && !loading && error.isEmpty { Button("현재 자료 Excel 내보내기"){var rows=[["구분","매장","날짜","내용","세부자료"]];for g in filtered{for r in g.rows{rows.append([g.section,g.store,r.date,r.text,r.details.joined(separator:"\n")])}};exportDoc=SheetDocument(data:XLSX.make(rows));exportPresented=true}.buttonStyle(.bordered) }
        }.padding() }.navigationTitle(item.title).navigationBarTitleDisplayMode(.inline).task{await load()}.refreshable{await load()}.toolbar{Button{Task{await load()}}label:{Image(systemName:"arrow.clockwise")}.disabled(loading)}.fileExporter(isPresented:$exportPresented,document:exportDoc,contentType:.xlsx,defaultFilename:"매장운영센터_"+item.title+"_"+dateKey()){result in if case .failure=result{error="파일 저장 실패"}}
    }
}
private struct ChecksView:View {
    let item:MenuItem; @EnvironmentObject private var api:OwnerAPI
    @State private var items:[CheckItem]=[]
    @State private var states:[String:Bool]=[:]
    @State private var verified=false
    @State private var busy=false
    @State private var pending=true
    @State private var error=""
    @State private var store=""
    @State private var search=""
    private var shown:[CheckItem]{items.filter{(!pending || states[$0.id] != true) && (store.isEmpty || $0.store==store) && (search.isEmpty || ($0.title+" "+$0.detail).localizedCaseInsensitiveContains(search))}}
    func load() async { guard !busy else{return};busy=true;verified=false;error="";defer{busy=false};do {
        if item.id=="notices"{items=CheckItem.notices(try await api.document("owner_data/notices").content)}
        else {let m=try await api.document("owner_data/manage");let o=try await api.document("owner_data/orders");let s=try await api.document("owner_data/stock");items=CheckItem.tasks(manage:m.content,orders:o.content,stock:s.content)}
        let docs=try await api.list("owner_checks");var values:[String:Bool]=[:]
        for d in docs {if let b=(d.fields["checked"] as? JSON)?["booleanValue"] as? Bool {values[d.id]=b}}
        states=values;verified=true
    }catch{self.error="확인 상태를 조회하지 못했습니다. 새로고침해 주세요."}}
    func toggle(_ c:CheckItem) async {guard verified,!busy else{return};busy=true;defer{busy=false};let next=states[c.id] != true
        do {let saved=try await api.commit(collection:"owner_checks",key:c.id,fields:["kind":fsText(c.kind),"checked":["booleanValue":next]])
            guard stringField(saved.fields,"kind")==c.kind,((saved.fields["checked"] as? JSON)?["booleanValue"] as? Bool)==next else{throw AppError.verification};states[c.id]=next
        }catch{verified=false;self.error="저장 또는 확인 실패. 새로고침으로 실제 서버 상태를 확인해 주세요."}
    }
    var body:some View { List {
        Section{Text(item.id=="notices" ? "운영센터 내 읽음 상태 · OMS 원문 읽음과 별개":"점주 확인 상태 · 직원 완료 보고와 별개").font(.footnote)
            if verified{Text("미확인 \(items.filter{states[$0.id] != true}.count)건 / 전체 \(items.count)건")}
            if busy{ProgressView()};if !error.isEmpty{Text(error).foregroundStyle(.orange)}
            Toggle("미확인만 표시",isOn:$pending)
            if item.id=="checks"{Picker("매장",selection:$store){Text("전체").tag("");ForEach(stores,id:\.self){Text($0).tag($0)}}}
        }
        ForEach(shown){c in Section{
            Text(c.title).font(.headline);Text([c.store,c.date].filter{!$0.isEmpty}.joined(separator:" · ")).font(.caption).foregroundStyle(.secondary);Text(c.detail).font(.subheadline)
            Button {Task{await toggle(c)}} label:{ Label(!verified ? "상태 확인 필요":states[c.id]==true ? "확인 완료 · 취소":item.id=="notices" ? "읽음 확인":"확인 완료",systemImage:states[c.id]==true && verified ? "checkmark.circle.fill":"circle") }.disabled(!verified || busy)
        }}
        if shown.isEmpty && verified{Text("표시할 항목이 없습니다.")}
    }.navigationTitle(item.title).navigationBarTitleDisplayMode(.inline).searchable(text:$search).task{await load()}.refreshable{await load()} }
}
private struct LedgerPanel:View {
    let mode:String,store:String;@EnvironmentObject private var api:OwnerAPI
    @State private var month=String(dateKey().prefix(7))
    @State private var entries:[String:LedgerEntry]=[:]
    @State private var verified=false
    @State private var busy=false
    @State private var error=""
    @State private var editing:LedgerEntry?
    @State private var closing=ParsedData("")
    @State private var exportDoc: SheetDocument?
    @State private var exportPresented=false
    private var selectedStores:[String]{store.isEmpty ? stores:[store]}
    private var validMonth:Bool{match("^[0-9]{4}-(0[1-9]|1[0-2])$",month) != nil}
    func load() async{guard !busy else{return};busy=true;verified=false;error="";defer{busy=false};do{let docs=try await api.list("owner_ledger");var saved:[String:LedgerEntry]=[:];for d in docs{let e=LedgerEntry.from(d.fields);if d.id==e.id{saved[e.id]=e}};entries=saved;verified=true}catch{self.error="장부 조회 실패. 입력을 잠갔습니다."}
        do{closing=ParsedData(try await api.document("owner_data/closing").content)}catch{closing=ParsedData("")}
    }
    func entry(_ s:String,_ kind:String,_ category:String)->LedgerEntry{let blank=LedgerEntry(store:s,month:month,kind:kind,category:category);return entries[blank.id] ?? blank}
    private func rowForExport(_ e:LedgerEntry)->[String]{[e.store,e.month,e.kind,e.label,e.amount.map{String($0)} ?? "",e.expected.map{String($0)} ?? "",e.received.map{String($0)} ?? "",e.difference.map{String($0)} ?? ""]}
    private func monthlyNet(_ s:String)->(Int64?,Bool,String){
        var monthly:[(String,Int64)]=[];var daily:[String:Int64]=[:]
        var calendar=Calendar(identifier:.gregorian);calendar.timeZone=TimeZone(identifier:"Asia/Seoul") ?? .current;let formatter=DateFormatter();formatter.locale=Locale(identifier:"en_US_POSIX");formatter.timeZone=TimeZone(identifier:"Asia/Seoul");formatter.dateFormat="yyyy-MM-dd";formatter.isLenient=false
        guard let first=formatter.date(from:month+"-01"),let days=calendar.range(of:.day,in:.month,for:first)?.count else{return (nil,false,"월 자료 미확인")}
        let last=month+"-"+String(format:"%02d",days)
        for group in closing.groups where group.store==s {for r in group.rows{
            guard let m=match("순매출 ([0-9,]+)원",r.text),let v=Int64(m[1].replacingOccurrences(of:",",with:"")) else{continue}
            if group.section=="월별 매출 원본 (조회 기준)" && r.text.contains(" | "+month+" | "){monthly.append((r.date,v))}
            else if group.section=="확정 마감 자료 (각 월별, 확보된 일자만)" && r.date.hasPrefix(month+"-"){daily[r.date]=v}
        }}
        if let m=monthly.sorted(by:{$0.0>$1.0}).first{return (m.1,m.0>=last,"월별 원본 · "+m.0+" 조회")}
        return (daily.isEmpty ? nil:daily.values.reduce(0,+),daily.count==days,"일별 마감 자료 · "+String(daily.count)+"/"+String(days)+"일")
    }
    func save(_ e:LedgerEntry) async throws{guard verified else{throw AppError.unauthorized};do{let d=try await api.commit(collection:"owner_ledger",key:e.id,fields:e.fields);let saved=LedgerEntry.from(d.fields);guard saved==e else{throw AppError.verification};entries[e.id]=saved}catch{verified=false;self.error="저장 또는 읽기 검증 실패. 장부를 새로고침하세요.";throw error}}
    var body:some View{VStack(alignment:.leading,spacing:10){
        Text("월별 점주 장부").font(.headline);Text("빈칸은 미확인, 0은 실제 0원. 원본 매출·발주는 변경하지 않습니다.").font(.caption)
        TextField("YYYY-MM",text:$month).textFieldStyle(.roundedBorder).keyboardType(.numbersAndPunctuation)
        if busy{ProgressView()};if !error.isEmpty{Text(error).foregroundStyle(.orange)}
        if !validMonth{Text("귀속월을 YYYY-MM 형식으로 입력하세요.").font(.caption).foregroundStyle(.orange)}
        if verified && validMonth{ForEach(selectedStores,id:\.self){s in
            Text(s).font(.headline).foregroundStyle(.yellow)
            if mode != "reconcile" {let net=monthlyNet(s);let costs=LedgerEntry.costs.compactMap{entry(s,"cost",$0.id).amount};let total=costs.reduce(0,+);Text("순매출 "+won(net.0)+" · "+net.2).font(.subheadline);Text("비용 "+won(costs.isEmpty ? nil:total)+" · "+String(costs.count)+"/6항목").font(.caption);Text(net.1 && costs.count==6 && net.0 != nil ? "입력 비용 차감 손익 "+won(net.0!-total):"월 손익 미확정 · 누락 자료 확인").foregroundStyle(.yellow).font(.subheadline)}
            if mode != "reconcile" {ForEach(LedgerEntry.costs){pair in let e=entry(s,"cost",pair.id);HStack{Text(e.label);Spacer();Text(won(e.amount));if mode=="profit"{Button("수정"){editing=e}.buttonStyle(.bordered)}}}}
            if mode != "profit"{ForEach(LedgerEntry.payments){pair in let e=entry(s,"payment",pair.id);VStack(alignment:.leading){HStack{Text(e.label).bold();Spacer();if mode=="reconcile"{Button("수정"){editing=e}.buttonStyle(.bordered)}};Text("예정 "+won(e.expected)+" · 실제 "+won(e.received));Text("차이 "+won(e.difference)).font(.caption).foregroundStyle(.secondary)}}}
        }}
        if verified && validMonth{Button("월 장부 Excel 내보내기"){var rows=[["매장","귀속월","구분","항목","실제 비용","예정 입금","실제 입금","차이"]];for s in selectedStores{for c in LedgerEntry.costs{rows.append(rowForExport(entry(s,"cost",c.id)))};for c in LedgerEntry.payments{rows.append(rowForExport(entry(s,"payment",c.id)))}};exportDoc=SheetDocument(data:XLSX.make(rows));exportPresented=true}.buttonStyle(.bordered)}
        Button("장부 새로고침"){Task{await load()}}.disabled(busy)
    }.padding().background(Color(uiColor:.secondarySystemGroupedBackground),in:RoundedRectangle(cornerRadius:16)).task{await load()}.sheet(item:$editing){e in LedgerEditor(entry:e,save:save)}.fileExporter(isPresented:$exportPresented,document:exportDoc,contentType:.xlsx,defaultFilename:"점주월장부_"+month){result in if case .failure=result{error="파일 저장 실패"}}}
}
private struct LedgerEditor:View{
    @Environment(\.dismiss) private var dismiss;let entry:LedgerEntry;let save:(LedgerEntry) async throws -> Void
    @State private var a=""
    @State private var b=""
    @State private var error=""
    @State private var busy=false
    private func parse(_ string:String)throws->Int64?{let s=string.trimmingCharacters(in:.whitespaces).replacingOccurrences(of:",",with:"");if s.isEmpty{return nil};guard match("^[0-9]{1,13}$",s) != nil,let n=Int64(s),n<=1_000_000_000_000 else{throw AppError.invalid};return n}
    var body:some View{NavigationStack{Form{Section(entry.store+" · "+entry.month+" · "+entry.label){
        TextField(entry.kind=="cost" ? "실제 비용":"예정 입금",text:$a).keyboardType(.numberPad)
        if entry.kind=="payment"{TextField("실제 입금",text:$b).keyboardType(.numberPad)}
        Text("미확인 금액은 빈칸으로 두세요.").font(.caption)
        if !error.isEmpty{Text(error).foregroundStyle(.orange)}
        Button("서버에 저장"){busy=true;Task{defer{busy=false};do{var e=entry;if e.kind=="cost"{e.amount=try parse(a)}else{e.expected=try parse(a);e.received=try parse(b)};try await save(e);dismiss()}catch{self.error="입력값 또는 저장 상태를 확인하세요. 장부 새로고침 후 재시도하세요."}}}.disabled(busy)
    }}.navigationTitle("장부 수정").toolbar{ToolbarItem(placement:.cancellationAction){Button("취소"){dismiss()}.disabled(busy)}}.onAppear{a=(entry.kind=="cost" ? entry.amount:entry.expected).map(String.init) ?? "";b=entry.received.map(String.init) ?? ""}}}
}

// A small dependency-free spreadsheet exporter. Store ZIP entries without compression.
private extension UTType { static let xlsx=UTType(filenameExtension:"xlsx") ?? .data }
private struct SheetDocument:FileDocument {
    static var readableContentTypes:[UTType]{[.xlsx]}
    let data:Data
    init(data:Data){self.data=data}
    init(configuration:ReadConfiguration)throws{guard let data=configuration.file.regularFileContents else{throw AppError.invalid};self.data=data}
    func fileWrapper(configuration:WriteConfiguration)throws->FileWrapper{FileWrapper(regularFileWithContents:data)}
}
private enum XLSX {
    static func xml(_ s:String)->String {
        var safe="";for c in s.unicodeScalars where (c.value>=32 && c.value != 0xFFFE && c.value != 0xFFFF) || [UInt32(9),10,13].contains(c.value) { safe.unicodeScalars.append(c) }
        return safe.replacingOccurrences(of:"&",with:"&amp;").replacingOccurrences(of:"<",with:"&lt;").replacingOccurrences(of:">",with:"&gt;").replacingOccurrences(of:"\"",with:"&quot;")
    }
    static func make(_ rows:[[String]])->Data {
        let head="<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
        let sheet=rows.enumerated().map{ri,row in "<row r=\"\(ri+1)\">"+row.enumerated().map{ci,val in "<c r=\"\(column(ci))\(ri+1)\" t=\"inlineStr\"><is><t xml:space=\"preserve\">\(xml(val))</t></is></c>"}.joined()+"</row>"}.joined()
        let entries:[(String,String)]=[
        ("[Content_Types].xml",head+"<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>"),
        ("_rels/.rels",head+"<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>"),
        ("xl/workbook.xml",head+"<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"매장자료\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>"),
        ("xl/_rels/workbook.xml.rels",head+"<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>"),
        ("xl/worksheets/sheet1.xml",head+"<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>"+sheet+"</sheetData></worksheet>")]
        return zip(entries.map{($0.0,Data($0.1.utf8))})
    }
    static func column(_ n:Int)->String {var x=n+1;var c="";while x>0{x-=1;c=String(UnicodeScalar(65+x%26)!)+c;x/=26};return c}
    static func crc(_ data:Data)->UInt32{var c:UInt32=0xffffffff;for b in data{c ^= UInt32(b);for _ in 0..<8{c=(c&1)==1 ? (c>>1)^0xedb88320:c>>1}};return c^0xffffffff}
    static func zip(_ entries:[(String,Data)])->Data {
        var out=Data(),central=Data()
        for (name,body) in entries {let n=Data(name.utf8),size=UInt32(body.count),offset=UInt32(out.count),checksum=crc(body)
            out.le32(0x04034b50);out.le16(20);out.le16(0x0800);out.le16(0);out.le16(0);out.le16(33);out.le32(checksum);out.le32(size);out.le32(size);out.le16(UInt16(n.count));out.le16(0);out.append(n);out.append(body)
            central.le32(0x02014b50);central.le16(20);central.le16(20);central.le16(0x0800);central.le16(0);central.le16(0);central.le16(33);central.le32(checksum);central.le32(size);central.le32(size);central.le16(UInt16(n.count));central.le16(0);central.le16(0);central.le16(0);central.le16(0);central.le32(0);central.le32(offset);central.append(n)
        }
        let start=UInt32(out.count);out.append(central);out.le32(0x06054b50);out.le16(0);out.le16(0);out.le16(UInt16(entries.count));out.le16(UInt16(entries.count));out.le32(UInt32(central.count));out.le32(start);out.le16(0);return out
    }
}
private extension Data {
    mutating func le16(_ n:UInt16){append(UInt8(truncatingIfNeeded:n));append(UInt8(truncatingIfNeeded:n>>8))}
    mutating func le32(_ n:UInt32){for shift in [0,8,16,24]{append(UInt8(truncatingIfNeeded:n>>shift))}}
}
