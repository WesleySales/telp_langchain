-- Cardápio de exemplo (pratos baianos). MERGE evita duplicar a cada reinício.
MERGE INTO prato (id, nome, descricao, preco, disponivel) KEY (id) VALUES
 (1,  'Moqueca de Peixe',      'Peixe cozido no leite de coco e azeite de dendê, com pirão e arroz', 89.90, TRUE),
 (2,  'Moqueca de Camarão',    'Camarões no leite de coco e dendê, com pirão e arroz',               99.90, TRUE),
 (3,  'Bobó de Camarão',       'Creme de aipim com camarão, leite de coco e dendê',                  79.90, TRUE),
 (4,  'Acarajé',               'Bolinho de feijão-fradinho frito no dendê, com vatapá e camarão',    18.00, TRUE),
 (5,  'Abará',                 'Massa de feijão-fradinho cozida na folha de bananeira',              16.00, TRUE),
 (6,  'Vatapá',                'Creme de pão, amendoim, castanha, leite de coco e dendê',            34.90, TRUE),
 (7,  'Caruru',                'Quiabo refogado com camarão seco, amendoim e dendê',                 32.90, TRUE),
 (8,  'Xinxim de Galinha',     'Frango com camarão seco, amendoim, castanha e dendê',                59.90, TRUE),
 (9,  'Sarapatel',             'Miúdos de porco temperados, servido com arroz e farinha',            44.90, FALSE),
 (10, 'Cocada Baiana',         'Doce de coco queimado',                                              9.90,  TRUE);

-- Garante que novos pratos cadastrados não colidam com os IDs fixos acima.
ALTER TABLE prato ALTER COLUMN id RESTART WITH 100;
