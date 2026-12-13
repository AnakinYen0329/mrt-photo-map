-- 台北捷運車站種子資料
-- 來源：臺北市資料大平臺「臺北捷運車站資料服務」（data.taipei，政府資料開放授權條款-第1版），UpdateTime 20260902
-- StationPosition 為 {經度,緯度}，已轉為 latitude / longitude 欄位。
-- 計數方式（官方／維基的 118 站算法）：122 個路線車站代碼（文湖 24、淡水信義 28＋新北投支線 1、松山新店 19＋小碧潭 1、中和新蘆 26、板南 23），
-- 其中西門、中正紀念堂、古亭、東門這 4 個轉乘站算 1 站，其餘轉乘站算 2 站，122-4=118。
-- 因此共 118 筆：109 個實體車站，另為 9 個轉乘站（大安、忠孝復興、南京復興、台北車站、中山、民權西路、松江南京、忠孝新生、南港展覽館）
-- 各加一筆第二路線的 entry，站名與經緯度與原站相同，code 與 line 為第二條路線；原站保留合併代碼（如 "BR09,R05"）。
-- 注意：此來源未含環狀線（Y07-Y20）車站，環狀線不算在官方 118 裡；環狀線 14 站於第 5 步另行補入（見檔尾），補完共 132 筆、119 個實體站。
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 1, 'BR01', '文湖線', '動物園', 24.998205, 121.579501 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 1);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 2, 'BR02', '文湖線', '木柵', 24.99824, 121.573127 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 2);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 3, 'BR03', '文湖線', '萬芳社區', 24.99857, 121.568088 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 3);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 4, 'BR04', '文湖線', '萬芳醫院', 24.99932, 121.558092 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 4);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 5, 'BR05', '文湖線', '辛亥', 25.005455, 121.5570455 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 5);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 6, 'BR06', '文湖線', '麟光', 25.018495, 121.5588335 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 6);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 7, 'BR07', '文湖線', '六張犁', 25.02381, 121.55302 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 7);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 8, 'BR08', '文湖線', '科技大樓', 25.02612, 121.5434615 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 8);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 9, 'BR09,R05', '文湖線', '大安', 25.033311, 121.54237 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 9);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 10, 'BR10,BL15', '文湖線', '忠孝復興', 25.041749, 121.545026 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 10);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 11, 'BR12', '文湖線', '中山國中', 25.06085, 121.544215 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 11);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 12, 'BR13', '文湖線', '松山機場', 25.0629075, 121.55201 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 12);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 13, 'BR14', '文湖線', '大直', 25.07943, 121.54679 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 13);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 14, 'BR15', '文湖線', '劍南路', 25.08483, 121.5555825 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 14);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 15, 'BR16', '文湖線', '西湖', 25.08216, 121.567227 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 15);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 16, 'BR17', '文湖線', '港墘', 25.08007, 121.57516 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 16);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 17, 'BR18', '文湖線', '文德', 25.078455, 121.5849995 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 17);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 18, 'BR19', '文湖線', '內湖', 25.083675, 121.594363 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 18);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 19, 'BR20', '文湖線', '大湖公園', 25.083805, 121.602214 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 19);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 20, 'BR21', '文湖線', '葫洲', 25.07271, 121.6071455 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 20);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 21, 'BR22', '文湖線', '東湖', 25.067455, 121.611535 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 21);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 22, 'BR23', '文湖線', '南港軟體園區', 25.05992, 121.615 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 22);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 23, 'BR24,BL23', '文湖線', '南港展覽館', 25.054919, 121.616861 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 23);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 24, 'R01', '淡水信義線', '廣慈/奉天宮', 25.0375827, 121.581789 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 24);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 25, 'R02', '淡水信義線', '象山', 25.032395, 121.570116 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 25);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 26, 'R03', '淡水信義線', '台北101/世貿', 25.032865, 121.563667 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 26);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 27, 'R04', '淡水信義線', '信義安和', 25.033015, 121.552326 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 27);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 28, 'R06', '淡水信義線', '大安森林公園', 25.033225, 121.536151 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 28);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 29, 'R07', '淡水信義線', '東門', 25.033894, 121.528766 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 29);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 30, 'R08,G10', '淡水信義線', '中正紀念堂', 25.032767, 121.518273 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 30);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 31, 'R09', '淡水信義線', '台大醫院', 25.041399, 121.51602 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 31);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 32, 'R10,BL12', '淡水信義線', '台北車站', 25.04631, 121.517415 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 32);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 33, 'R11,G14', '淡水信義線', '中山', 25.052621, 121.520364 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 33);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 34, 'R12', '淡水信義線', '雙連', 25.057575, 121.520685 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 34);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 35, 'R13,O11', '淡水信義線', '民權西路', 25.06235, 121.519585 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 35);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 36, 'R14', '淡水信義線', '圓山', 25.0714085, 121.520074 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 36);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 37, 'R15', '淡水信義線', '劍潭', 25.0842015, 121.5249545 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 37);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 38, 'R16', '淡水信義線', '士林', 25.0934925, 121.52623 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 38);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 39, 'R17', '淡水信義線', '芝山', 25.102718, 121.522546 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 39);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 40, 'R18', '淡水信義線', '明德', 25.109815, 121.518785 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 40);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 41, 'R19', '淡水信義線', '石牌', 25.114455, 121.515572 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 41);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 42, 'R20', '淡水信義線', '唭哩岸', 25.1208515, 121.506234 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 42);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 43, 'R21', '淡水信義線', '奇岩', 25.1254705, 121.50114 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 43);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 44, 'R22', '淡水信義線', '北投', 25.1318185, 121.4986475 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 44);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 45, 'R22A', '淡水信義線', '新北投', 25.1369315, 121.5025955 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 45);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 46, 'R23', '淡水信義線', '復興崗', 25.137497, 121.485456 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 46);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 47, 'R24', '淡水信義線', '忠義', 25.1309225, 121.4732975 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 47);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 48, 'R25', '淡水信義線', '關渡', 25.12551, 121.467 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 48);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 49, 'R26', '淡水信義線', '竹圍', 25.1369, 121.45955 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 49);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 50, 'R27', '淡水信義線', '紅樹林', 25.15399, 121.4588 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 50);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 51, 'R28', '淡水信義線', '淡水', 25.167745, 121.445805 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 51);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 52, 'G01', '松山新店線', '新店', 24.95761, 121.53746 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 52);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 53, 'G02', '松山新店線', '新店區公所', 24.96744, 121.5413 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 53);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 54, 'G03', '松山新店線', '七張', 24.97545, 121.542985 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 54);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 55, 'G01A', '松山新店線', '小碧潭', 24.97188, 121.53058 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 55);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 56, 'G04', '松山新店線', '大坪林', 24.9827205, 121.54134 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 56);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 57, 'G05', '松山新店線', '景美', 24.992824, 121.5406975 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 57);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 58, 'G06', '松山新店線', '萬隆', 25.001978, 121.539008 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 58);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 59, 'G07', '松山新店線', '公館', 25.014781, 121.534358 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 59);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 60, 'G08', '松山新店線', '台電大樓', 25.020733, 121.5281435 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 60);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 61, 'G09,O05', '松山新店線', '古亭', 25.026373, 121.522868 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 61);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 62, 'G11', '松山新店線', '小南門', 25.035585, 121.51088 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 62);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 63, 'G13', '松山新店線', '北門', 25.049554, 121.510184 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 63);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 64, 'G15,O08', '松山新店線', '松江南京', 25.052693, 121.53285 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 64);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 65, 'G16,BR11', '松山新店線', '南京復興', 25.052044, 121.544303 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 65);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 66, 'G17', '松山新店線', '台北小巨蛋', 25.05152, 121.552549 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 66);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 67, 'G18', '松山新店線', '南京三民', 25.051588, 121.56471 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 67);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 68, 'G19', '松山新店線', '松山', 25.050118, 121.577706 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 68);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 69, 'O01', '中和新蘆線', '南勢角', 24.990065, 121.509237 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 69);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 70, 'O02', '中和新蘆線', '景安', 24.99392, 121.505114 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 70);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 71, 'O03', '中和新蘆線', '永安市場', 25.002895, 121.511225 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 71);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 72, 'O04', '中和新蘆線', '頂溪', 25.013858, 121.515462 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 72);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 73, 'O09', '中和新蘆線', '行天宮', 25.05924, 121.53315 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 73);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 74, 'O10', '中和新蘆線', '中山國小', 25.062665, 121.526609 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 74);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 75, 'O12', '中和新蘆線', '大橋頭', 25.06322, 121.5130035 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 75);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 76, 'O13', '中和新蘆線', '台北橋', 25.063075, 121.500575 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 76);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 77, 'O14', '中和新蘆線', '菜寮', 25.059451, 121.491421 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 77);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 78, 'O15', '中和新蘆線', '三重', 25.05571, 121.48422 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 78);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 79, 'O16', '中和新蘆線', '先嗇宮', 25.04632, 121.47165 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 79);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 80, 'O17', '中和新蘆線', '頭前庄', 25.039735, 121.461655 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 80);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 81, 'O18', '中和新蘆線', '新莊', 25.03608, 121.45218 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 81);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 82, 'O19', '中和新蘆線', '輔大', 25.03279, 121.435735 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 82);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 83, 'O20', '中和新蘆線', '丹鳳', 25.029073, 121.422422 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 83);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 84, 'O21', '中和新蘆線', '迴龍', 25.022107, 121.411757 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 84);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 85, 'O50', '中和新蘆線', '三重國小', 25.070275, 121.49701 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 85);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 86, 'O51', '中和新蘆線', '三和國中', 25.07646, 121.486795 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 86);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 87, 'O52', '中和新蘆線', '徐匯中學', 25.080485, 121.479945 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 87);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 88, 'O53', '中和新蘆線', '三民高中', 25.085425, 121.473365 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 88);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 89, 'O54', '中和新蘆線', '蘆洲', 25.09152, 121.46471 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 89);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 90, 'BL01', '板南線', '頂埔', 24.96012, 121.4205 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 90);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 91, 'BL02', '板南線', '永寧', 24.96682, 121.43613 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 91);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 92, 'BL03', '板南線', '土城', 24.97313, 121.44432 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 92);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 93, 'BL04', '板南線', '海山', 24.985305, 121.44873 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 93);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 94, 'BL05', '板南線', '亞東醫院', 24.99828, 121.452465 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 94);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 95, 'BL06', '板南線', '府中', 25.008465, 121.459276 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 95);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 96, 'BL07', '板南線', '板橋', 25.013825, 121.462305 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 96);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 97, 'BL08', '板南線', '新埔', 25.02327, 121.468055 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 97);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 98, 'BL09', '板南線', '江子翠', 25.030265, 121.47257 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 98);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 99, 'BL10', '板南線', '龍山寺', 25.03528, 121.500325 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 99);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 100, 'BL11,G12', '板南線', '西門', 25.042025, 121.508175 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 100);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 101, 'BL13', '板南線', '善導寺', 25.04468, 121.523885 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 101);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 102, 'BL14,O07', '板南線', '忠孝新生', 25.042498, 121.53321 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 102);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 103, 'BL16', '板南線', '忠孝敦化', 25.041505, 121.55045 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 103);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 104, 'BL17', '板南線', '國父紀念館', 25.04137, 121.557815 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 104);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 105, 'BL18', '板南線', '市政府', 25.041135, 121.565685 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 105);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 106, 'BL19', '板南線', '永春', 25.040855, 121.5762 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 106);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 107, 'BL20', '板南線', '後山埤', 25.044715, 121.58227 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 107);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 108, 'BL21', '板南線', '昆陽', 25.0504585, 121.5932285 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 108);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 109, 'BL22', '板南線', '南港', 25.052035, 121.60697 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 109);
-- 轉乘站第二路線 entry（站名、經緯度與原站相同；南京復興第二路線為文湖線 BR11，原站已是松山新店線 G16）
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 110, 'R05', '淡水信義線', '大安', 25.033311, 121.54237 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 110);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 111, 'BL15', '板南線', '忠孝復興', 25.041749, 121.545026 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 111);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 112, 'BR11', '文湖線', '南京復興', 25.052044, 121.544303 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 112);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 113, 'BL12', '板南線', '台北車站', 25.04631, 121.517415 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 113);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 114, 'G14', '松山新店線', '中山', 25.052621, 121.520364 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 114);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 115, 'O11', '中和新蘆線', '民權西路', 25.06235, 121.519585 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 115);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 116, 'O08', '中和新蘆線', '松江南京', 25.052693, 121.53285 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 116);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 117, 'O07', '中和新蘆線', '忠孝新生', 25.042498, 121.53321 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 117);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 118, 'BL23', '板南線', '南港展覽館', 25.054919, 121.616861 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 118);

-- 環狀線第一階段 Y07-Y20 共 14 站（第 5 步補入，2026-12-11）
-- 座標來源：臺北捷運公司車站資訊頁的 Google 地圖座標（web.metro.taipei），
-- 例如十四張 Latitude=24.984333, Longitude=121.527698、幸福 25.050282, 121.460216；
-- 轉乘站大坪林、景安、頭前庄與上方 data.taipei 座標完全一致，板橋為環狀線站體位置（與板南線 BL07 略有距離）。
-- 注意：新北捷運 TDX 平台的 MRTStationListMCT.xml（2026-12-11 版）多站座標錯位
-- （例如十四張寫成南港座標、秀朗橋重複大坪林），故不採用該檔座標。
-- 計數：官方台北捷運 118 筆不含環狀線；加上環狀線 14 筆共 132 筆。
-- 其中大坪林、景安、板橋、頭前庄與既有站同名（轉乘），新增實體站 10 個，實體站共 109+10=119 個。
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 119, 'Y07', '環狀線', '大坪林', 24.9827205, 121.54134 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 119);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 120, 'Y08', '環狀線', '十四張', 24.984333, 121.527698 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 120);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 121, 'Y09', '環狀線', '秀朗橋', 24.9905493, 121.5250505 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 121);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 122, 'Y10', '環狀線', '景平', 24.9919681, 121.5165532 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 122);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 123, 'Y11', '環狀線', '景安', 24.99392, 121.505114 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 123);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 124, 'Y12', '環狀線', '中和', 25.0019806, 121.4960519 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 124);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 125, 'Y13', '環狀線', '橋和', 25.0044131, 121.4904608 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 125);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 126, 'Y14', '環狀線', '中原', 25.0084104, 121.4841593 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 126);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 127, 'Y15', '環狀線', '板新', 25.0144914, 121.4722124 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 127);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 128, 'Y16', '環狀線', '板橋', 25.015156, 121.464825 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 128);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 129, 'Y17', '環狀線', '新埔民生', 25.026125, 121.466839 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 129);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 130, 'Y18', '環狀線', '頭前庄', 25.039735, 121.461655 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 130);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 131, 'Y19', '環狀線', '幸福', 25.050282, 121.460216 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 131);
INSERT INTO station (id, code, line, name, latitude, longitude) SELECT 132, 'Y20', '環狀線', '新北產業園區', 25.0615483, 121.4599257 WHERE NOT EXISTS (SELECT 1 FROM station WHERE id = 132);
