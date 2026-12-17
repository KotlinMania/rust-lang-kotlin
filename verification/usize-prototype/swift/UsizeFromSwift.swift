import Testing
import Template

@Suite("Usize from Swift")
struct TemplateExportTests {
    @Test("A value class crosses to Swift as a type of its own")
    func testUsize() throws {
        typealias T = ExportedKotlinPackages.io.github.kotlinmania.template
        let seven = T.toUsize(UInt32(7))
        #expect(seven.toULong() == 7)
        #expect(T.describe(value: seven) == "usize 7")
        #expect(T.describe(value: UInt64(7)) == "u64 7")
        #expect(T.Usize.Companion.shared.MAX.toULong() == UInt64.max)
        let holder = T.Holder(len: seven, spare: nil)
        #expect(holder.grow(by: seven).toULong() == 14)
        #expect(holder.spare == nil)
        #expect(T.lengths().count == 2)
    }
}
