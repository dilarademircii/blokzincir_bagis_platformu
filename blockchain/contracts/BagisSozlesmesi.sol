// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

contract BagisSozlesmesi {

    address public yonetici;

    // Kampanyalara ait toplam bağış tutarları
    mapping(uint256 => uint256) public kampanyaToplamlari;

    // Her cüzdanın kampanyaya yaptığı bağış
    mapping(uint256 => mapping(address => uint256))
        public cuzdanBagislari;

    // Bağış gerçekleştiğinde yayımlanan etkinlik
    event BagisYapildi(
        uint256 indexed kampanyaId,
        address indexed bagisci,
        uint256 tutar,
        uint256 zaman
    );

    // Para çekildiğinde yayımlanan etkinlik
    event ParaCekildi(
        address indexed alici,
        uint256 tutar
    );

    constructor() {
        yonetici = msg.sender;
    }

    // Bağış yapma
    function bagisYap(uint256 kampanyaId) external payable {

        require(kampanyaId > 0, "Gecersiz kampanya ID");
        require(msg.value > 0, "Bagis tutari sifir olamaz");

        kampanyaToplamlari[kampanyaId] += msg.value;

        cuzdanBagislari[kampanyaId][msg.sender] += msg.value;

        emit BagisYapildi(
            kampanyaId,
            msg.sender,
            msg.value,
            block.timestamp
        );
    }

    // Sadece sözleşme yöneticisi para çekebilir
    function paraCek(
        address payable alici,
        uint256 tutar
    ) external {

        require(msg.sender == yonetici, "Yetkisiz islem");
        require(alici != address(0), "Gecersiz adres");
        require(tutar > 0, "Tutar sifir olamaz");
        require(address(this).balance >= tutar, "Yetersiz bakiye");

        (bool basarili, ) = alici.call{value: tutar}("");

        require(basarili, "Para transferi basarisiz");

        emit ParaCekildi(alici, tutar);
    }

    // Sözleşmenin toplam ETH bakiyesi
    function toplamBakiye() external view returns (uint256) {
        return address(this).balance;
    }
}
