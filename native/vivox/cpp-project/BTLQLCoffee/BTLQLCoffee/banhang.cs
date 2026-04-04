using System;
using System.Collections.Generic;
using System.Data;
using System.Drawing;
using System.Windows.Forms;
using System.Configuration;
using System.Data.SqlClient;

namespace BTLQLCoffee
{
    public partial class banhang : Form
    {
        private string strConn = ConfigurationManager.ConnectionStrings["MyConn"]?.ConnectionString;

        public banhang()
        {
            InitializeComponent();
        }

        private void banhang_Load(object sender, EventArgs e)
        {
            LoadMenu();
        }

        public void LoadMenu()
        {
            DataTable dataTable = new DataTable();

            try
            {
                using (SqlConnection conn = new SqlConnection(strConn))
                {
                    string query = "SELECT mahang, tenhang, giaban FROM hanghoa WHERE giaban > 0";

                    using (SqlCommand cmd = new SqlCommand(query, conn))
                    {
                        SqlDataAdapter adapter = new SqlDataAdapter(cmd);
                        conn.Open();
                        adapter.Fill(dataTable);
                    }
                }

                flowLayoutPanel1.Controls.Clear();

                if (dataTable.Rows.Count == 0)
                {
                    MessageBox.Show("Không tìm thấy món ăn nào!", "Thông báo");
                    return;
                }

                foreach (DataRow item in dataTable.Rows)
                {
                    int idMon = Convert.ToInt32(item["mahang"]);
                    string tenMon = item["tenhang"].ToString();
                    double giaMon = Convert.ToDouble(item["giaban"]);

                    Panel foodCard = CreateFoodPanel(idMon, tenMon, giaMon);
                    flowLayoutPanel1.Controls.Add(foodCard);
                }
            }
            catch (Exception ex)
            {
                MessageBox.Show("Lỗi hệ thống: " + ex.Message, "Thông báo lỗi");
            }
        }

        private Panel CreateFoodPanel(int id, string name, double price)
        {
            Panel pnl = new Panel
            {
                Size = new Size(150, 180),
                BackColor = Color.NavajoWhite,
                Margin = new Padding(15),
                BorderStyle = BorderStyle.FixedSingle,
                Cursor = Cursors.Hand,
                Tag = id
            };

            Label lblName = new Label
            {
                Text = name.ToUpper(),
                Dock = DockStyle.Top,
                TextAlign = ContentAlignment.MiddleCenter,
                Font = new Font("Segoe UI", 10, FontStyle.Bold),
                Height = 50,
                BackColor = Color.Transparent
            };

            Label lblPrice = new Label
            {
                Text = price.ToString("N0") + " VNĐ",
                Dock = DockStyle.Bottom,
                TextAlign = ContentAlignment.MiddleCenter,
                ForeColor = Color.DarkRed,
                Font = new Font("Segoe UI", 9),
                Height = 30,
                BackColor = Color.Transparent
            };

            EventHandler foodItemClick = (sender, e) =>
            {
                MessageBox.Show($"Bạn đã chọn: {name}\nGiá: {price:N0} VNĐ", "Xác nhận Order");
            };

            pnl.Click += foodItemClick;
            lblName.Click += foodItemClick;
            lblPrice.Click += foodItemClick;

            pnl.Controls.Add(lblName);
            pnl.Controls.Add(lblPrice);

            return pnl;
        }

        private void panel2_Paint(object sender, PaintEventArgs e) { }
        private void banhang_Load_1(object sender, EventArgs e) { }
    }
}