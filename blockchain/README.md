# BagisSozlesmesi

- Ağ: Ethereum Sepolia
- Chain ID: `11155111`
- Sözleşme adresi: `0x1E857D23Af68ec39a39b3336f071AA5967A6724d`
- Solidity compiler: `0.8.20+commit.a1b79de6`
- Doğrulanmış kaynak ve ABI: [Etherscan](https://sepolia.etherscan.io/address/0x1E857D23Af68ec39a39b3336f071AA5967A6724d#code)

Bu kaynak kodu mevcut Sepolia sözleşme kaydından alınmıştır. Sözleşme yeniden deploy edilmemiştir; yukarıdaki mevcut Sepolia adresi kullanılmaktadır.

## Harcama kayıt sözleşmesi (yeni sürüm taslağı)

- Kaynak: [`contracts/HarcamaKayitSozlesmesi.sol`](contracts/HarcamaKayitSozlesmesi.sol)
- ABI: [`src/main/resources/blockchain/HarcamaKayitSozlesmesi.abi.json`](../src/main/resources/blockchain/HarcamaKayitSozlesmesi.abi.json)
- Hedef ağ: Sepolia, chain ID `11155111`
- Deploy edilmiş adres: **yok**
- Yapılandırma: `BLOCKCHAIN_EXPENSE_CONTRACT_ADDRESS`
- Compiler: Solidity `0.8.20` veya uyumlu `^0.8.20`

Bu taslak mevcut `BagisSozlesmesi` dosyasını veya adresini değiştirmez. Kurum
yöneticisi `proposeExpense` ile harcama kimliğini, kurum/kampanya kimliğini,
wei tutarını, tedarikçi cüzdanını ve kanıt dosyasının SHA-256 hash'ini kaydeder.
Farklı ve allowlist'te bulunan bir harcama onaylayıcısı
`approveExpense` çağırınca `ExpenseRecorded` olayı yayımlanır. Aynı harcama
kimliği ikinci kez önerilemez; öneren, kendisini onaylayamaz.

Sözleşme **ETH tutmaz ve transfer etmez**. Zincir kaydı, harcamanın yapıldığına
veya tedarikçiye ödeme gönderildiğine ilişkin kanıt değildir; yalnızca iki
yetkili cüzdanın harcama verileri ve kanıt hash'i üzerinde imzaladığı kayıt
attestasyonudur. Para ödemesi/payout akışı ayrı tasarım ve onay gerektirir.

Deploy sonrası sözleşme sahibi `setInstitutionManager` ile kurum-yönetici
cüzdan eşleşmelerini, `setExpenseApprover` ile sistem onaylayıcı cüzdanlarını
zincire kaydetmelidir. Bu yönetim işlemleri wallet-owner işlemleridir; backend
bunları imzalamaz veya göndermez. Deployment, allowlist değişikliği ve gerçek
zincir işlemleri kullanıcı onayı olmadan yapılmayacaktır. Adres ve tarama
başlangıç bloğu ancak deploy doğrulanıp onaylandıktan sonra yapılandırılmalıdır.
